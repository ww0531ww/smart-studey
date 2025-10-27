package com.ww0531ww.smartlearning.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ww0531ww.smartlearning.entity.Question;
import com.baomidou.mybatisplus.extension.service.IService;
import com.ww0531ww.smartlearning.vo.AiGenerateRequestVo;
import com.ww0531ww.smartlearning.vo.QuestionImportVo;
import com.ww0531ww.smartlearning.vo.QuestionQueryVO;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 题目业务服务接口 - 定义题目相关的业务逻辑
 * 
 * Spring Boot三层架构教学要点：
 * 1. Service层：业务逻辑层，位于Controller和Mapper之间
 * 2. 接口设计：定义业务方法规范，便于不同实现类的切换
 * 3. 继承IService：使用MyBatis Plus提供的通用服务接口，减少重复代码
 * 4. 事务管理：Service层是事务的边界，复杂业务操作应该加@Transactional
 * 5. 业务封装：将复杂的数据操作封装成有业务意义的方法
 * 
 * MyBatis Plus教学：
 * - IService<T>：提供基础的CRUD方法（save、update、remove、list等）
 * - 自定义方法：在接口中定义特定业务需求的方法
 * - 实现类：继承ServiceImpl<Mapper, Entity>并实现自定义业务方法
 * 
 * 设计原则：
 * - 单一职责：专门处理题目相关的业务逻辑
 * - 开闭原则：通过接口定义，便于扩展新的实现
 * - 依赖倒置：Controller依赖接口而不是具体实现
 * 
 * @author 智能学习平台开发团队
 * @version 1.0
 */
public interface QuestionService extends IService<Question> {


    /**
     * 分页查询题目列表
     * @param questionPage
     * @param questionQueryVO
     */
    void questionPageQuery(Page<Question> questionPage, QuestionQueryVO questionQueryVO);

    /**
     * 根据id查询题目
     * @param id
     * @return
     */
    Question questionQueryById(Long id);

    /**
     * 添加新题目
     * @param question
     */
    void saveQuestion(Question question);

    /**
     * 修改题目信息
     * @param id
     * @param question
     */
    void updateQuestion(Long id, Question question);

    /**
     * 删除题目
     * @param id
     */
    void deleteQuestion(Long id);

    /**
     * 获取热门题目
     * @param size
     * @return
     */
    List<Question> getHotQuestion(Integer size);

    /**
     * 预览Excel文件内容（不入库）
     * @param file
     * @return
     */
    List<QuestionImportVo> previewExcel(MultipartFile file) throws IOException;

    /**
     * 从Excel文件批量导入题目
     * @param questions
     * @return
     */
    String batchImportQuestions(List<QuestionImportVo> questions);

    /**
     * 使用AI生成题目（预览，不入库）
     * @param request
     * @return
     */
    List<QuestionImportVo> aiGenerateQuestion(AiGenerateRequestVo request) throws InterruptedException;
}