package com.ww0531ww.smartlearning.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ww0531ww.smartlearning.entity.AnswerRecord;
import com.ww0531ww.smartlearning.entity.ExamRecord;
import com.ww0531ww.smartlearning.entity.Paper;
import com.ww0531ww.smartlearning.entity.Question;
import com.ww0531ww.smartlearning.mapper.AnswerRecordMapper;
import com.ww0531ww.smartlearning.mapper.ExamRecordMapper;
import com.ww0531ww.smartlearning.service.AnswerRecordService;
import com.ww0531ww.smartlearning.service.ExamService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.service.PaperService;
import com.ww0531ww.smartlearning.service.QWenAiService;
import com.ww0531ww.smartlearning.vo.StartExamVo;
import com.ww0531ww.smartlearning.vo.SubmitAnswerVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


/**
 * 考试服务实现类
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ExamServiceImpl extends ServiceImpl<ExamRecordMapper, ExamRecord> implements ExamService {

    private final PaperService paperService;
    private final AnswerRecordMapper answerRecordMapper;
    private final AnswerRecordService answerRecordService;
    private final QWenAiService qWenAiService;

    /**
     * 创建和保存考试记录（开始考试）
     * @param startExamVo 考试开始信息
     * @return 考试记录
     */
    @Override
    public ExamRecord saveExam(StartExamVo startExamVo) {
        // 查询当前学生当前试卷是否存在进行中的考试记录
        ExamRecord examRecord = query().eq("exam_id", startExamVo.getPaperId())
                .eq("student_name", startExamVo.getStudentName())
                .eq("status", "进行中").one();
        // 如果存在进行中的考试记录，则返回
        if (examRecord != null) {
            log.warn("该学生已开始考试，请勿重复开始！");
            return examRecord;
        }
        // 不存在，则创建新考试记录
        examRecord = new ExamRecord();
        examRecord.setExamId(startExamVo.getPaperId());
        examRecord.setStudentName(startExamVo.getStudentName());
        examRecord.setStatus("进行中");
        examRecord.setStartTime(LocalDateTime.now());
        examRecord.setWindowSwitches(0);
        save(examRecord);
        return examRecord;
    }

    /**
     * 根据ID查询考试记录
     * @param id 考试记录ID
     * @return 考试记录
     */
    @Override
    public ExamRecord getExamRecordById(Integer id) {
        // 查询考试记录
        ExamRecord examRecord = getById(id);
        // 如果不存在，则抛出异常
        if (examRecord == null) {
            throw new RuntimeException("考试记录不存在，请重新开始考试！");
        }
        // 查询试卷信息
        Paper paper = paperService.findPaperById(examRecord.getExamId());
        examRecord.setPaper(paper);
        // 查询答题记录
        List<AnswerRecord> answerRecords = answerRecordMapper.selectList(new QueryWrapper<AnswerRecord>().eq("exam_record_id", id));
        // 在开始考试时，答题记录为空，不用处理，只有提交答案时才会有答题记录，后续查看判卷时再根据题目的顺序给答题记录排序
        if (!ObjectUtils.isEmpty(answerRecords)) {
            List<Long> questionIds = paper.getQuestions().stream().map(Question::getId).toList();
            answerRecords.sort((a1, a2) -> {
                int index1 = questionIds.indexOf(a1.getQuestionId().longValue());
                int index2 = questionIds.indexOf(a2.getQuestionId().longValue());
                return index1 - index2;
            });
            examRecord.setAnswerRecords(answerRecords);
        }
        return examRecord;
    }

    /**
     * 提交考试答案（结束考试）
     * @param examRecordId 考试记录ID
     * @param answers 考试答案
     */
    @Override
    public void submitExam(Integer examRecordId, List<SubmitAnswerVo> answers) throws InterruptedException {
        // 如果有答题记录，将集合转换成答题记录集合保存
        if (!ObjectUtils.isEmpty(answers)) {
            List<AnswerRecord> answerRecords = answers.stream()
                    .map(a1 -> new AnswerRecord(examRecordId, a1.getQuestionId(), a1.getUserAnswer())).toList();
            answerRecordService.saveBatch(answerRecords);
        }
        // 更新考试记录
        ExamRecord examRecord = getById(examRecordId);
        examRecord.setStatus("已完成");
        examRecord.setEndTime(LocalDateTime.now());
        updateById(examRecord);

        // 调用ai智能判卷接口
        gradeExam(examRecordId);
    }

    /**
     * ai智能判卷
     *
     * @param examRecordId 考试记录ID
     */
    @Override
    public ExamRecord gradeExam(Integer examRecordId) throws InterruptedException {
        // 获取考试记录（此时包含了答题记录和试卷）
        ExamRecord examRecord = getExamRecordById(examRecordId);
        Paper paper = examRecord.getPaper();
        // 如果试卷不存在，无法判卷
        if (paper == null) {
            examRecord.setStatus("已批阅");
            // ai评价
            examRecord.setAnswers("考试对应试卷已经不存在，无法批阅！");
            examRecord.setScore(0);
            updateById(examRecord);
            log.warn("id为{}的考试对应试卷已经不存在，无法批阅！", examRecordId);
            return examRecord;
        }
        // 如果没有答题记录，直接0分
        List<AnswerRecord> answerRecords = examRecord.getAnswerRecords();
        if (ObjectUtils.isEmpty(answerRecords)) {
            examRecord.setStatus("已批阅");
            // ai评价
            examRecord.setAnswers("考生没有答题，直接0分！");
            examRecord.setScore(0);
            updateById(examRecord);
            log.warn("id为{}的考试由于学生没有答题，直接0分！", examRecordId);
            return examRecord;
        }
        // 记录考试得分，正确题数
        int score = 0;
        int correctCount = 0;
        // 将试卷中的题目转换成Map，以便根据题目ID获取题目答案
        Map<Long, Question> questionMap = paper.getQuestions().stream().collect(Collectors.toMap(Question::getId, q -> q));
        // 遍历答题记录
        for (AnswerRecord answerRecord : answerRecords) {
            Question question = questionMap.get(answerRecord.getQuestionId().longValue());
            // 如果对应的题目被删除，判断下一题
            if (question == null) {
                answerRecord.setScore(0);
                answerRecord.setAiCorrection("题目出现问题，暂时无法批阅！");
                continue;
            }
            // 获取题目答案和用户答案
            String answer = question.getAnswer().getAnswer();
            String userAnswer = answerRecord.getUserAnswer();
            // 如果是判断题，将答案转换成TRUE或FALSE
            if ("JUDGE".equals(question.getType())) {
                userAnswer = "T".equals(userAnswer) ? "TRUE" : "FALSE";
            }
            try {
                // 非简答题
                if (!"TEXT".equals(question.getType())) {
                    // 如果是多选题
                    if ("CHOICE".equals(question.getType()) && question.getMulti() == true) {
                        // 完全正确
                        if (answer.equalsIgnoreCase(userAnswer)) {
                            answerRecord.setIsCorrect(1);
                            answerRecord.setScore(question.getPaperScore().intValue());
                        }
                        // 部分正确
                        else if (answer.contains(userAnswer)) {
                            answerRecord.setIsCorrect(2);
                            answerRecord.setScore(question.getPaperScore().intValue() / 2);
                        }
                        // 错误
                        else {
                            answerRecord.setIsCorrect(0);
                            answerRecord.setScore(0);
                        }
                    // 单选题或简答题
                    } else {
                        // 正确
                        if (answer.equalsIgnoreCase(userAnswer)) {
                            answerRecord.setIsCorrect(1);
                            answerRecord.setScore(question.getPaperScore().intValue());
                        }
                        // 错误
                        else {
                            answerRecord.setIsCorrect(0);
                            answerRecord.setScore(0);
                        }
                    }
                    // 简答题
                } else {
                    // 构建判题提示词并且调用大模型
                    String prompt = qWenAiService.buildGradingPrompt(question, userAnswer, question.getPaperScore().intValue());
                    String response = qWenAiService.callLLM(prompt);
                    JSONObject jsonObject = JSONObject.parseObject(response);
                    // 获取ai判分
                    Integer aiScore = jsonObject.getInteger("score");
                    // 完全正确
                    if (aiScore >= question.getPaperScore().intValue()) {
                        answerRecord.setIsCorrect(1);
                        answerRecord.setScore(question.getPaperScore().intValue());
                        answerRecord.setAiCorrection(jsonObject.getString("feedback"));
                    }
                    // 错误
                    else if (aiScore <= 0) {
                        answerRecord.setIsCorrect(0);
                        answerRecord.setScore(0);
                        answerRecord.setAiCorrection(jsonObject.getString("reason"));
                    }
                    // 部分正确
                    else {
                        answerRecord.setIsCorrect(2);
                        answerRecord.setScore(aiScore);
                        answerRecord.setAiCorrection(jsonObject.getString("reason"));
                    }
                }
            } catch (Exception e) {
                // 出现异常，直接0分
                answerRecord.setIsCorrect(0);
                answerRecord.setScore(0);
                answerRecord.setAiCorrection("判题过程出错，先0分处理！");
            }
            // 更新得分和正确题目数
            score += answerRecord.getScore();
            if (answerRecord.getIsCorrect() == 1) {
                correctCount++;
            }
        }
        // 答题记录批量更新
        answerRecordService.updateBatchById(answerRecords);
        examRecord.setStatus("已批阅");
        examRecord.setScore(score);
        // 构建评价提示词并调用大模型
        String summaryPrompt = qWenAiService.buildSummaryPrompt(score, paper.getTotalScore().intValue(), paper.getQuestionCount(), correctCount);
        String summary = qWenAiService.callLLM(summaryPrompt);
        examRecord.setAnswers(summary);
        updateById(examRecord);
        return examRecord;
    }
}