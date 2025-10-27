package com.ww0531ww.smartlearning.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ww0531ww.smartlearning.entity.PaperQuestion;
import com.ww0531ww.smartlearning.entity.Question;
import com.ww0531ww.smartlearning.entity.QuestionAnswer;
import com.ww0531ww.smartlearning.entity.QuestionChoice;
import com.ww0531ww.smartlearning.mapper.PaperQuestionMapper;
import com.ww0531ww.smartlearning.mapper.QuestionAnswerMapper;
import com.ww0531ww.smartlearning.mapper.QuestionChoiceMapper;
import com.ww0531ww.smartlearning.mapper.QuestionMapper;
import com.ww0531ww.smartlearning.service.QWenAiService;
import com.ww0531ww.smartlearning.service.QuestionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.utils.ExcelUtil;
import com.ww0531ww.smartlearning.vo.AiGenerateRequestVo;
import com.ww0531ww.smartlearning.vo.QuestionImportVo;
import com.ww0531ww.smartlearning.vo.QuestionQueryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.aop.framework.AopContext;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeansException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.ww0531ww.smartlearning.common.CacheConstants.*;

/**
 * 题目Service实现类
 * 实现题目相关的业务逻辑
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class QuestionServiceImpl extends ServiceImpl<QuestionMapper, Question> implements QuestionService {

    private final QuestionMapper questionMapper;
    private final QuestionAnswerMapper questionAnswerMapper;
    private final QuestionChoiceMapper questionChoiceMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QWenAiService qWenAiService;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 分页查询题目列表
     * @param questionPage
     * @param questionQueryVO
     */
    @Override
    public void questionPageQuery(Page<Question> questionPage, QuestionQueryVO questionQueryVO) {
        questionMapper.questionPageQuery(questionPage, questionQueryVO);
    }

    /**
     * 根据ID查询题目信息
     * @param id
     */
    @Override
    public Question questionQueryById(Long id) {
        Question question = getById(id);
        if (question == null) {
            throw new RuntimeException("查询的题目不存在！");
        }
        QuestionAnswer answer = questionAnswerMapper.selectOne(new QueryWrapper<QuestionAnswer>().eq("question_id", id));
        question.setAnswer(answer);
        // 如果是选择题，获取选项
        if ("CHOICE".equals(question.getType())) {
            List<QuestionChoice> choices = questionChoiceMapper.selectList(new QueryWrapper<QuestionChoice>().eq("question_id", id));
            question.setChoices(choices);
        }
        // 异步更新题目分数
        new Thread(() -> incrementQuestionScore(id)).start();
        return question;
    }

    /**
     * 添加新题目
     * @param question
     */
    // 添加事务，所有异常都回滚
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveQuestion(Question question) {
        // 判断题目是否已存在
        Long count = query().eq("title", question.getTitle()).eq("type", question.getType()).count();
        if (count > 0) {
            throw new RuntimeException("在%s类型下，已存在名为%s的题目！".formatted(question.getType(), question.getTitle()));
        }
        // 保存题目
        save(question);
        // 保存答案和选项
        QuestionAnswer answer = question.getAnswer();
        answer.setQuestionId(question.getId());
        // 如果是选择题，提取出正确答案，并设置选项的序号和题目ID
        if ("CHOICE".equals(question.getType())) {
            StringBuilder sb = getAnswer(question);
            // 设置答案
            answer.setAnswer(sb.toString());
        }
        // 保存答案和选项
        questionAnswerMapper.insert(answer);
        questionChoiceMapper.insertBatch(question.getChoices());
    }

    /**
     * 修改题目信息
     * @param id
     * @param question
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateQuestion(Long id, Question question) {
        Long count = query().eq("title", question.getTitle()).ne("id", id).count();
        if (count > 0) {
            throw new RuntimeException("在%s类型下，已存在名为%s的题目！".formatted(question.getType(), question.getTitle()));
        }
        updateById(question);
        QuestionAnswer answer = question.getAnswer();
        // 如果是选择题，删除原有的所有选项，提取出正确答案，并设置选项的序号和题目ID
        if ("CHOICE".equals(question.getType())) {
            questionChoiceMapper.delete(new QueryWrapper<QuestionChoice>().eq("question_id", id));
            StringBuilder sb = getAnswer(question);
            // 设置答案
            answer.setAnswer(sb.toString());
        }
        // 保存答案和选项
        questionAnswerMapper.updateById(answer);
        questionChoiceMapper.insertBatch(question.getChoices());
    }

    /**
     * 删除题目
     * @param id
     */
    @Transactional(rollbackFor = Exception.class)
    @Override
    public void deleteQuestion(Long id) {
        LambdaQueryWrapper<PaperQuestion> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(PaperQuestion::getQuestionId, id);
        Long count = paperQuestionMapper.selectCount(queryWrapper);
        if (count > 0) {
            throw new RuntimeException("id为%s的题目已被试卷使用，使用次数为：%s，删除失败！".formatted(id, count));
        }
        // 删除答案和选项
        questionAnswerMapper.delete(new QueryWrapper<QuestionAnswer>().eq("question_id", id));
        questionChoiceMapper.delete(new QueryWrapper<QuestionChoice>().eq("question_id", id));
        // 删除热门题目中的题目id
        redisTemplate.opsForZSet().remove(POPULAR_QUESTIONS_KEY, id);
        // 删除题目
        removeById(id);
    }

    /**
     * 获取热门题目
     * @param size
     * @return
     */
    @Override
    public List<Question> getHotQuestion(Integer size) {
        List<Question> list = new ArrayList<>();
        // 从redis中获取热门题目的id
        Set<Object> hot = redisTemplate.opsForZSet().reverseRangeByScore(POPULAR_QUESTIONS_KEY, 0, size - 1);
        // 根据id查询题目
        List<Long> ids = null;
        if (!ObjectUtils.isEmpty(hot)) {
            ids = hot.stream().map(id -> Long.valueOf(id.toString())).toList();
            String join = StringUtils.join(ids, ",");
            list = query().in("id", ids).last("order by field(id," + join + ")").list();
        }
        // 如果数量不足，则从数据库中查询，但需要排除已经添加到集合的题目
        int diff = size - list.size();
        if (diff > 0) {
            LambdaQueryWrapper<Question> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.notIn(!ObjectUtils.isEmpty(ids), Question::getId, ids)
                    .orderByDesc(Question::getUpdateTime).last("limit " + diff);
            List<Question> add = list(queryWrapper);
            list.addAll(add);
        }
        // 给每个题目设置答案和选项
        addAnswerAndChoicesToQuestionList(list);
        return list;
    }

    /**
     * 预览导入的Excel文件
     * @param file
     * @return
     */
    @Override
    public List<QuestionImportVo> previewExcel(MultipartFile file) throws IOException {
        // 判断文件是否为空
        if (file.isEmpty()) {
            throw new RuntimeException("上传文件为空！");
        }
        // 判断文件格式
        String filename = file.getOriginalFilename();
        if (!filename.endsWith("xlsx") && !filename.endsWith("xls")) {
            throw new RuntimeException("上传文件格式错误，必须为xlsx或xls格式！");
        }
        return ExcelUtil.parseExcel(file);
    }

    /**
     * 批量导入题目
     * @param questions
     * @return
     */
    @Override
    public String batchImportQuestions(List<QuestionImportVo> questions) {
        // 判断数据是否为空
        if (ObjectUtils.isEmpty(questions)) {
            throw new RuntimeException("批量导入失败，传递数据为空！");
        }
        // 记录成功导入题目数量
        int count = 0;
        // 遍历需要导入的数据
        for (QuestionImportVo questionImportVo : questions) {
            try {
                // 转换成Question对象
                Question question = new Question();
                BeanUtils.copyProperties(questionImportVo, question);
                // 如果是选择题，将QuestionImportVo中的选项转成QuestionChoice
                if ("CHOICE".equals(question.getType())) {
                    List<QuestionChoice> choices = new ArrayList<>(questionImportVo.getChoices().size());
                    questionImportVo.getChoices().forEach(choice -> {
                        QuestionChoice questionChoice = new QuestionChoice();
                        BeanUtils.copyProperties(choice, questionChoice);
                        choices.add(questionChoice);
                    });
                    // 设置到题目中
                    question.setChoices(choices);
                }
                QuestionAnswer answer = new QuestionAnswer();
                // 如果是判断题，将QuestionImportVo中的答案转成大写
                if ("JUDGE".equals(question.getType())) {
                    answer.setAnswer(questionImportVo.getAnswer().toUpperCase());
                } else {
                    answer.setAnswer(questionImportVo.getAnswer());
                }
                answer.setKeywords(questionImportVo.getKeywords());
                question.setAnswer(answer);
                ((QuestionService) AopContext.currentProxy()).saveQuestion(question);
                count++;
            } catch (Exception e) {
                log.error("保存“{}”题目失败！", questionImportVo.getTitle());
            }
        }
        return "批量导入题目成功%s条，一共%s条".formatted(count, questions.size());
    }

    /**
     * AI生成题目
     * @param request
     * @return
     */
    @Override
    public List<QuestionImportVo> aiGenerateQuestion(AiGenerateRequestVo request) throws InterruptedException {
        // 根据请求参数生成提示词
        String prompt = qWenAiService.buildPrompt(request);
        // 调用大模型生成题目
        String response = qWenAiService.callLLM(prompt);
        // 解析大模型返回的JSON数据
        int start = response.indexOf("```json");
        int end = response.lastIndexOf("```");
        // 如果格式正确，则解析
        if (start != -1 && end != -1 && start < end) {
            // 获取有效部分
            String result = response.substring(start + 7, end);
            // 开始解析
            JSONObject jsonObject = JSONObject.parseObject(result);
            List<QuestionImportVo> questionImportVoList = new ArrayList<>();
            JSONArray questions = jsonObject.getJSONArray("questions");
            for (int i = 0; i < questions.size(); i++) {
                QuestionImportVo questionImportVo = new QuestionImportVo();
                JSONObject object = questions.getJSONObject(i);
                questionImportVo.setTitle(object.getString("title"));
                questionImportVo.setType(object.getString("type"));
                questionImportVo.setMulti(object.getBoolean("multi"));
                questionImportVo.setCategoryId(request.getCategoryId());
                questionImportVo.setDifficulty(object.getString("difficulty"));
                questionImportVo.setScore(object.getInteger("score"));
                questionImportVo.setAnalysis(object.getString("analysis"));
                questionImportVo.setAnswer(object.getString("answer"));
                // 如果是选择题，则将选项转换成QuestionImportVo.ChoiceImportDto的集合
                if ("CHOICE".equals(questionImportVo.getType())) {
                    JSONArray choices = object.getJSONArray("choices");
                    List<QuestionImportVo.ChoiceImportDto> choiceImportDtoList = new ArrayList<>();
                    for (int j = 0; j < choices.size(); j++) {
                        QuestionImportVo.ChoiceImportDto choiceImportDto = new QuestionImportVo.ChoiceImportDto();
                        choiceImportDto.setContent(choices.getJSONObject(j).getString("content"));
                        choiceImportDto.setIsCorrect(choices.getJSONObject(j).getBoolean("isCorrect"));
                        choiceImportDto.setSort(choices.getJSONObject(j).getInteger("sort"));
                        choiceImportDtoList.add(choiceImportDto);
                    }
                    questionImportVo.setChoices(choiceImportDtoList);
                }
                questionImportVoList.add(questionImportVo);
            }
            return questionImportVoList;
        }
        throw new RuntimeException("大模型返回数据格式有误，无法解析！具体数据为：%s".formatted(response));
    }

    /**
     * 给访问的题目增加分值，用于热题榜排序
     * @param questionId 题目ID
     */
    private void incrementQuestionScore(Long questionId) {
        Double score = redisTemplate.opsForZSet().incrementScore(POPULAR_QUESTIONS_KEY, questionId, 1.0);
        log.info("题目ID为{}的题目已增加1分，累计后分数为：{}", questionId, score);
    }

    /**
     * 提取出题目的答案，并设置选项的序号和题目ID
     * @param question
     * @return
     */
    @NotNull
    private StringBuilder getAnswer(Question question) {
        StringBuilder sb = new StringBuilder();
        AtomicInteger i = new AtomicInteger(0);
        // 遍历选项
        question.getChoices().forEach(choice -> {
            // 设置选项的排序序号和题目ID
            // 删除选项的ID、创建时间和更新时间(用于更新题目时)
            choice.setId(null);
            choice.setCreateTime(null);
            choice.setUpdateTime(null);

            choice.setSort(i.get());
            choice.setQuestionId(question.getId());
            // 判断选项是否为正确答案，如果是，则将选项的字母添加到StringBuilder中
            if (Boolean.TRUE.equals(choice.getIsCorrect())) {
                if (!sb.isEmpty()) {
                    sb.append(",");
                }
                sb.append((char) ('A' + i.get()));
            }
            i.getAndIncrement();
        });
        return sb;
    }

    /**
     * 添加答案和选项到题目列表中（给定题目信息但没有答案和选项时使用）
     * @param questionList
     * @return
     */
    private void addAnswerAndChoicesToQuestionList(List<Question> questionList) {
        // 获取题目ID列表
        List<Long> ids = questionList.stream().map(Question::getId).toList();
        // 根据题目ID列表查询答案
        List<QuestionAnswer> answers = questionAnswerMapper.selectList(new QueryWrapper<QuestionAnswer>().in("question_id", ids));
        // 将答案列表转换为Map结构，key为题目ID，value为答案对象本身
        Map<Long, QuestionAnswer> answerMap = answers.stream().collect(Collectors.toMap(QuestionAnswer::getQuestionId, answer -> answer));
        // 根据题目ID列表查询选项
        List<QuestionChoice> choices = questionChoiceMapper.selectList(new QueryWrapper<QuestionChoice>().in("question_id", ids));
        // 将选项列表转换为Map结构，key为题目ID，value为选项集合
        Map<Long, List<QuestionChoice>> choiceMap = choices.stream().collect(Collectors.groupingBy(QuestionChoice::getQuestionId));
        // 遍历题目列表，为每个题目添加答案和选项
        for (Question question : questionList) {
            QuestionAnswer answer = answerMap.getOrDefault(question.getId(), null);
            question.setAnswer(answer);
            List<QuestionChoice> choiceList = choiceMap.getOrDefault(question.getId(), Collections.emptyList());
            question.setChoices(choiceList);
        }
    }
}