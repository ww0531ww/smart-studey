package com.ww0531ww.smartlearning.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.ww0531ww.smartlearning.entity.ExamRecord;
import com.ww0531ww.smartlearning.entity.Paper;
import com.ww0531ww.smartlearning.entity.PaperQuestion;
import com.ww0531ww.smartlearning.entity.Question;
import com.ww0531ww.smartlearning.mapper.*;
import com.ww0531ww.smartlearning.service.PaperQuestionService;
import com.ww0531ww.smartlearning.service.PaperService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.vo.AiPaperVo;
import com.ww0531ww.smartlearning.vo.PaperVo;
import com.ww0531ww.smartlearning.vo.RuleVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * 试卷服务实现类
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaperServiceImpl extends ServiceImpl<PaperMapper, Paper> implements PaperService {

    private final QuestionMapper questionMapper;
    private final PaperQuestionService paperQuestionService;
    private final ExamRecordMapper examRecordMapper;
    private final PaperQuestionMapper paperQuestionMapper;
    private final QuestionServiceImpl questionService;

    /**
     * 根据条件查询试卷
     * @param name   试卷名称
     * @param status 试卷状态
     * @return 试卷列表
     */
    @Override
    public List<Paper> findPaperByConditions(String name, String status) {
        LambdaQueryWrapper<Paper> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(!ObjectUtils.isEmpty(name), Paper::getName, name);
        queryWrapper.eq(!ObjectUtils.isEmpty(status), Paper::getStatus, status);
        return list(queryWrapper);
    }

    /**
     * 根据ID查询试卷
     * @param id 试卷ID
     * @return 试卷信息
     */
    @Override
    public Paper findPaperById(Integer id) {
        // 查询试卷信息
        Paper paper = getById(id);
//        List<PaperQuestion> paperQuestionList = paperQuestionMapper.selectList(new QueryWrapper<PaperQuestion>().eq("paper_id", id));
//        List<Long> questionIds = paperQuestionList.stream().map(PaperQuestion::getQuestionId).toList();
//        List<Question> questions = questionMapper.selectList(new QueryWrapper<Question>().in("id", questionIds));
//        questionService.addAnswerAndChoicesToQuestionList(questions);
//        paper.setQuestions(questions);
        // 根据试卷ID查询题目
        List<Question> questions = questionMapper.findQuestionsByPaperId(id);
        // 判断试卷题目是否为空
        if (ObjectUtils.isEmpty(questions)) {
            log.warn("当前id为：%s的试卷没有题目，不能进行发布，可以编辑！".formatted(paper.getId()));
            return paper;
        }
        // 按题目类型排序
        questions.sort((q1, q2) -> Integer.compare(typeToInt(q1.getType()), typeToInt(q2.getType())));
        paper.setQuestions(questions);
        return paper;
    }

    /**
     * 创建试卷
     * @param paperVo 试卷信息
     * @return 创建的试卷信息
     */
    @Transactional
    @Override
    public Paper createPaper(PaperVo paperVo) {
        // 创建试卷并赋值
        Paper paper = new Paper();
        BeanUtils.copyProperties(paperVo, paper);
        // 默认设置为草稿
        paper.setStatus("DRAFT");
        if (ObjectUtils.isEmpty(paperVo.getQuestions())) {
            paper.setQuestionCount(0);
            paper.setTotalScore(BigDecimal.ZERO);
            save(paper);
            log.warn("当前创建试卷id：{}中没有题目，只能进行编辑，无法用于考试！", paper.getId());
            return paper;
        }
        // 计算总分和题目数量
        Map<Integer, BigDecimal> questions = paperVo.getQuestions();
        Set<Integer> questionIds = questions.keySet();
        double sum = questions.values().stream().mapToDouble(BigDecimal::doubleValue).sum();
        paper.setTotalScore(BigDecimal.valueOf(sum));
        paper.setQuestionCount(questionIds.size());
        // 保存试卷
        save(paper);
        // 保存试卷题目关系
        List<PaperQuestion> paperQuestionList = questions.entrySet().stream()
                .map(entry -> new PaperQuestion(paper.getId().intValue(), Long.valueOf(entry.getKey()), entry.getValue()))
                .toList();
        paperQuestionService.saveBatch(paperQuestionList);
        return paper;
    }

    /**
     * 智能组卷
     * @param aiPaperVo 试卷信息
     * @return 创建的试卷信息
     */
    @Override
    public Paper aiCreatePaper(AiPaperVo aiPaperVo) {
        // 创建试卷并赋值
        Paper paper = new Paper();
        BeanUtils.copyProperties(aiPaperVo, paper);
        // 默认设置为草稿
        paper.setStatus("DRAFT");
        save(paper);
        // 定义总题目数量和总分数
        int totalQuestionCount = 0;
        BigDecimal totalScore = BigDecimal.ZERO;
        // 循环规则（选择题，判断题，简答题）
        for (RuleVo rule : aiPaperVo.getRules()) {
            // 规则下不需要题目则继续循环
            if (rule.getCount() == 0) {
                continue;
            }
            // 查询符合规则的题目，题目分类id可能为空，为空则在所有该类别题目下查询
            LambdaQueryWrapper<Question> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(Question::getType, rule.getType().name());
            queryWrapper.in(!ObjectUtils.isEmpty(rule.getCategoryIds()), Question::getCategoryId, rule.getCategoryIds());
            List<Question> questions = questionMapper.selectList(queryWrapper);
            // 如果当前条件下没有题目则继续循环
            if (ObjectUtils.isEmpty(questions)) {
                continue;
            }
            // 校验：满足规则的题目数量和需要的题目数量进行比较，选择小的值
            int min = Math.min(questions.size(), rule.getCount());
            // 更新题目数量和总分信息
            totalQuestionCount += min;
            totalScore = totalScore.add(BigDecimal.valueOf((long) min * rule.getScore()));
            // 随机打乱题目顺序
            Collections.shuffle(questions);
            // 截取需要数量的题目
            List<Question> questionList = questions.subList(0, min);
            // 转换成PaperQuestion列表
            List<PaperQuestion> paperQuestionList = questionList.stream()
                    .map(q -> new PaperQuestion(paper.getId().intValue(), q.getId(), BigDecimal.valueOf(rule.getScore())))
                    .toList();
            // 批量保存试卷题目关系
            paperQuestionService.saveBatch(paperQuestionList);
        }
        // 更新试卷信息
        paper.setTotalScore(totalScore);
        paper.setQuestionCount(totalQuestionCount);
        updateById(paper);
        return paper;
    }

    /**
     * 更新试卷
     * @param id       试卷ID
     * @param paperVo 试卷信息
     * @return 更新后的试卷信息
     */
    @Override
    public Paper updatePaper(Integer id, PaperVo paperVo) {
        Paper paper = getById(id);
        // 检测当前试卷是否处于发布状态
        if ("PUBLISHED".equals(paper.getStatus())) {
            throw new RuntimeException("当前试卷处于发布状态，无法更新！");
        }
        // 检查更新后的名称是否重复
        QueryWrapper<Paper> queryWrapper = new QueryWrapper<>();
        queryWrapper.ne("id", id).eq("name", paperVo.getName());
        long count = count(queryWrapper);
        if (count > 0) {
            throw new RuntimeException("当前试卷名称已存在！");
        }
        // 覆盖试卷信息
        BeanUtils.copyProperties(paperVo, paper);
        Map<Integer, BigDecimal> questions = paperVo.getQuestions();
        Set<Integer> questionIds = questions.keySet();
        double sum = questions.values().stream().mapToDouble(BigDecimal::doubleValue).sum();
        paper.setTotalScore(BigDecimal.valueOf(sum));
        paper.setQuestionCount(questionIds.size());
        // 更新试卷信息
        updateById(paper);
        // 删除试卷题目关系并插入新数据
        paperQuestionService.remove(new QueryWrapper<PaperQuestion>().eq("paper_id", id));
        List<PaperQuestion> paperQuestionList = questions.entrySet().stream()
                .map(entry -> new PaperQuestion(paper.getId().intValue(), Long.valueOf(entry.getKey()), entry.getValue()))
                .toList();
        paperQuestionService.saveBatch(paperQuestionList);
        return paper;
    }

    /**
     * 删除试卷
     * @param id 试卷ID
     */
    @Transactional
    @Override
    public void deleteById(Integer id) {
        Paper paper = getById(id);
        // 检测当前试卷是否处于发布状态
        if ("PUBLISHED".equals(paper.getStatus())) {
            throw new RuntimeException("当前试卷处于发布状态，无法删除！");
        }
        // 检测当前试卷是否关联了考试记录
        Long count = examRecordMapper.selectCount(new QueryWrapper<ExamRecord>().eq("exam_id", id));
        if (count > 0) {
            throw new RuntimeException("当前试卷关联了%s条考试记录，无法删除！".formatted(count));
        }
        // 删除试卷题目关系
        paperQuestionService.remove(new QueryWrapper<PaperQuestion>().eq("paper_id", id));
        // 删除试卷
        removeById(id);
    }

    /**
     * 将类型（CHOICE,JUDGE,TEXT）转换为数字，方便排序
     * @param type
     * @return
     */
    private int typeToInt(String type) {
        return "CHOICE".equals(type) ? 1 : ("JUDGE".equals(type) ? 2 : 3);
    }
}