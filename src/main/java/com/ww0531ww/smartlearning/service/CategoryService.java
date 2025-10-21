package com.ww0531ww.smartlearning.service;

import com.ww0531ww.smartlearning.entity.Category;

import java.util.List;

public interface CategoryService {


    /**
     * 获取分类列表（包含题目数量）
     * @return
     */
    List<Category> findCategoryList();

    /**
     * 获取分类树形结构
     * @return
     */
    List<Category> findCategoryTreeList();

    /**
     * 保存分类
     *
     * @param category
     */
    void saveCategory(Category category);

    /**
     * 修改分类
     * @param category
     */
    void updateCategory(Category category);

    /**
     * 删除分类
     * @param id
     */
    void deleteCategory(Long id);
}