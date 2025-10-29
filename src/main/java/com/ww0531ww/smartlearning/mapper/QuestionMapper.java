package com.ww0531ww.smartlearning.mapper;


import com.baomidou.mybatisplus.core.metadata.IPage;
import com.ww0531ww.smartlearning.entity.Question;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ww0531ww.smartlearning.vo.QuestionQueryVO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 题目Mapper接口
 * 继承MyBatis Plus的BaseMapper，提供基础的CRUD操作
 */
public interface QuestionMapper extends BaseMapper<Question> {

    // 查询分类题目数量
    @Select("select category_id,count(id) count from questions where is_deleted = 0 group by category_id")
    List<Map<String, Long>> findCategoryQuestionCount();

    // 分页查询题目
    IPage<Question> questionPageQuery(IPage<Question> page, @Param("vo") QuestionQueryVO questionQueryVO);

    // 根据试卷ID查询题目（查询试卷详情使用）
    List<Question> findQuestionsByPaperId(Integer paperId);
} 