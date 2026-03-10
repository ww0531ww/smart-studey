package com.ww0531ww.smartlearning.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.entity.Category;
import com.ww0531ww.smartlearning.entity.Question;
import com.ww0531ww.smartlearning.mapper.CategoryMapper;
import com.ww0531ww.smartlearning.mapper.QuestionMapper;
import com.ww0531ww.smartlearning.service.CategoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl extends ServiceImpl<CategoryMapper, Category> implements CategoryService {
    private final QuestionMapper questionMapper;

    /**
     * 获取分类列表（包含题目数量）
     * @return
     */
    @Override
    public List<Category> findCategoryList() {
        // 获取所有分类
        List<Category> list = query().orderByAsc("sort").list();
        // 查询每个分类下的题目数量，每个Map结构为{"category_id":1,"count":25}
        List<Map<String, Long>> maps = questionMapper.findCategoryQuestionCount();
        // 将装Map的List转为Map结构，key为每个Map中category_id的值，value为count的值
        Map<Long, Long> collect = maps.stream().collect(Collectors.
                toMap(map -> map.get("category_id"), map -> map.get("count")));
        // 遍历分类列表，为每个分类设置题目数量
        for (Category category : list) {
            category.setCount(collect.getOrDefault(category.getId(), 0L));
        }
        return list;
    }

    /**
     * 获取分类树形结构
     * @return
     */
    @Override
    public List<Category> findCategoryTreeList() {
        // 获取所有分类
        List<Category> list = query().orderByAsc("sort").list();
        // 查询每个分类下的题目数量，每个Map结构为{"category_id":1,"count":25}
        List<Map<String, Long>> maps = questionMapper.findCategoryQuestionCount();
        // 将装Map的List转为Map结构，key为每个Map中category_id的值，value为count的值
        Map<Long, Long> collect = maps.stream().collect(Collectors.
                toMap(map -> map.get("category_id"), map -> map.get("count")));
        // 遍历分类列表，为每个分类设置题目数量
        for (Category category : list) {
            category.setCount(collect.getOrDefault(category.getId(), 0L));
        }
        // 按照父分类ID进行分组
        Map<Long, List<Category>> groupByParentId = list.stream().collect(Collectors.groupingBy(Category::getParentId));
        List<Category> topList = list.stream().
                filter(category -> category.getParentId() == 0).toList();
        for (Category category : topList) {
            List<Category> sonCategoryList = groupByParentId.getOrDefault(category.getId(), Collections.emptyList());
            category.setChildren(sonCategoryList);
//            Long sum = sonCategoryList.stream().collect(Collectors.summingLong(Category::getCount));
            Long sum = sonCategoryList.stream().mapToLong(Category::getCount).sum();
            category.setCount(category.getCount() + sum);
        }
        return topList;
    }

    /**
     * 保存分类
     * @param category
     */
    @Override
    public void saveCategory(Category category) {
        Long count = query().eq("parent_id", category.getParentId()).eq("name", category.getName()).count();
        if (count > 0) {
            throw new RuntimeException("同级分类下已存在相同名称的分类，添加失败");
        }
        save(category);
    }

    /**
     * 修改分类
     * @param category
     */
    @Override
    public void updateCategory(Category category) {
        Long count = query().eq("parent_id", category.getParentId())
                .eq("name", category.getName()).ne("id", category.getId()).count();
        if (count > 0) {
            throw new RuntimeException("同级分类下已存在相同名称的分类，更新失败");
        }
        updateById(category);
    }

    /**
     * 删除分类
     * @param id
     */
    @Override
    public void deleteCategory(Long id) {
        Category category = getById(id);
        if (category == null) {
            throw new RuntimeException("分类不存在！");
        }
        if (category.getParentId() == 0) {
            throw new RuntimeException("一级分类不允许删除！");
        }
        Long count = questionMapper.selectCount(new QueryWrapper<Question>().eq("category_id", category.getId()));
        if (count > 0) {
            throw new RuntimeException("该分类下已存在题目，请先删除该分类下的题目！");
        }
        removeById(id);
    }
}