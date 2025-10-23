package com.ww0531ww.smartlearning.service.impl;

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
import com.ww0531ww.smartlearning.service.QuestionService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.vo.QuestionQueryVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.jetbrains.annotations.NotNull;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
        addAnswerAndChoicesToQuestionList(list);
        return list;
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
     * 添加答案和选项到题目列表中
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