package com.ww0531ww.smartlearning.mapper;


import com.ww0531ww.smartlearning.entity.QuestionChoice;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 题目选项
 */
public interface QuestionChoiceMapper extends BaseMapper<QuestionChoice> {

    // 根据题目id查询题目选项
    @Select("SELECT * FROM question_choices WHERE is_deleted = 0 AND question_id = #{questionId} ORDER BY sort")
    List<QuestionChoice> queryChoiceByQuestionId(Integer questionId);

    // 批量插入
    void insertBatch(List<QuestionChoice> choices);
}