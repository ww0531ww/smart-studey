package com.ww0531ww.smartlearning.controller;

import com.ww0531ww.smartlearning.common.Result;
import com.ww0531ww.smartlearning.entity.Question;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.ww0531ww.smartlearning.service.QuestionService;
import com.ww0531ww.smartlearning.vo.QuestionQueryVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 题目控制器 - 处理题目相关的HTTP请求
 */
@Slf4j
@RestController  // @Controller + @ResponseBody，表示这是一个REST控制器，返回JSON数据
@RequestMapping("/api/questions")  // 设置基础URL路径，所有方法的URL都以此开头
@RequiredArgsConstructor
@CrossOrigin(origins = "*")  // 允许跨域访问，解决前后端分离开发中的跨域问题
@Tag(name = "题目管理", description = "题目相关的增删改查操作，包括分页查询、随机获取、热门推荐等功能")  // Swagger标签，用于分组显示API
public class QuestionController {

    private final QuestionService questionService;

    /**
     * 分页查询题目列表
     * @param page
     * @param size
     * @param questionQueryVO
     * @return
     */
    @GetMapping("/list")  // 映射GET请求到/api/questions/list
    @Operation(summary = "分页查询题目列表", description = "支持按分类、难度、题型、关键词进行多条件筛选的分页查询")  // Swagger接口描述
    public Result<Page<Question>> getQuestionList(
            @Parameter(description = "当前页码，从1开始", example = "1") @RequestParam(defaultValue = "1") Integer page,  // 参数描述
            @Parameter(description = "每页显示数量", example = "10") @RequestParam(defaultValue = "10") Integer size,
            QuestionQueryVO questionQueryVO) {
        Page<Question> questionPage = new Page<>(page, size);
        questionService.questionPageQuery(questionPage, questionQueryVO);
        log.info("查询第{}页，数据为：{}", page, questionPage.getRecords());
        return Result.success(questionPage);
    }
    
    /**
     * 根据ID查询单个题目详情
     * @param id 题目主键ID，通过URL路径传递
     * @return 题目详细信息，包含选项和答案
     */
    @GetMapping("/{id}")  // {id}是路径变量，会映射到方法参数
    @Operation(summary = "根据ID查询题目详情", description = "获取指定ID的题目完整信息，包括题目内容、选项、答案等详细数据")  // API描述
    public Result<Question> getQuestionById(
            @Parameter(description = "题目ID", example = "1") @PathVariable Long id) {
        Question question = questionService.questionQueryById(id);
        return Result.success(question);
    }
    
    /**
     * 创建新题目
     * @param question 前端提交的题目数据（JSON格式）
     * @return 创建成功后的题目信息
     */
    @PostMapping  // 映射POST请求到/api/questions
    @Operation(summary = "创建新题目", description = "添加新的考试题目，支持选择题、判断题、简答题等多种题型")  // API描述
    public Result<Question> createQuestion(@RequestBody Question question) {
        questionService.saveQuestion(question);
        log.info("添加成功，添加的题目信息为：{}", question);
        return Result.success(question);
    }
    
    /**
     * 更新题目信息
     * @param id 要更新的题目ID
     * @param question 更新的题目数据
     * @return 更新后的题目信息
     */
    @PutMapping("/{id}")  // 处理PUT请求
    @Operation(summary = "更新题目信息", description = "修改指定题目的内容、选项、答案等信息")  // API描述
    public Result<Question> updateQuestion(
            @Parameter(description = "题目ID") @PathVariable Long id, 
            @RequestBody Question question) {
        questionService.updateQuestion(id, question);
        log.info("更新成功，更新后的题目信息为：{}", question);
        return Result.success(question);
    }
    
    /**
     * 删除题目
     * @param id 要删除的题目ID
     * @return 删除操作结果
     */
    @DeleteMapping("/{id}")  // 处理DELETE请求
    @Operation(summary = "删除题目", description = "根据ID删除指定的题目，包括关联的选项和答案数据")  // API描述
    public Result<String> deleteQuestion(
            @Parameter(description = "题目ID") @PathVariable Long id) {
        questionService.deleteQuestion(id);
        log.info("删除成功，删除的题目ID为：{}", id);
        return Result.success("删除成功");
    }
    
    /**
     * 根据分类查询题目列表
     * 
     * 业务场景：题目管理时按分类浏览，组卷时按分类选择题目
     * 
     * @param categoryId 分类ID
     * @return 该分类下的所有题目
     */
    @GetMapping("/category/{categoryId}")  // 处理GET请求
    @Operation(summary = "按分类查询题目", description = "获取指定分类下的所有题目列表")  // API描述
    public Result<List<Question>> getQuestionsByCategory(
            @Parameter(description = "分类ID") @PathVariable Long categoryId) {

        return Result.success(null);
    }
    
    /**
     * 根据难度查询题目列表
     * 
     * 业务场景：按难度筛选题目，支持分层次教学
     * 
     * @param difficulty 难度等级（EASY/MEDIUM/HARD）
     * @return 指定难度的题目列表
     */
    @GetMapping("/difficulty/{difficulty}")  // 处理GET请求
    @Operation(summary = "按难度查询题目", description = "获取指定难度等级的题目列表")  // API描述
    public Result<List<Question>> getQuestionsByDifficulty(
            @Parameter(description = "难度等级，可选值：EASY(简单)/MEDIUM(中等)/HARD(困难)") @PathVariable String difficulty) {
        return Result.success(null);
    }
    
    /**
     * 随机获取题目 - 智能组卷核心功能
     * 
     * 算法思路：
     * 1. 根据条件筛选候选题目池
     * 2. 使用数据库RAND()函数或Java随机算法
     * 3. 保证题目不重复
     * 
     * 业务价值：
     * - 自动组卷：减少教师工作量
     * - 防止作弊：每次考试题目不同
     * - 个性化：根据难度和分类定制
     * 
     * @param count 需要的题目数量，默认10题
     * @param categoryId 限定分类，可选
     * @param difficulty 限定难度，可选
     * @return 随机选择的题目列表
     */
    @GetMapping("/random")  // 处理GET请求
    @Operation(summary = "随机获取题目", description = "按指定条件随机抽取题目，用于智能组卷功能")  // API描述
    public Result<List<Question>> getRandomQuestions(
            @Parameter(description = "需要获取的题目数量", example = "10") @RequestParam(defaultValue = "10") Integer count,
            @Parameter(description = "分类ID限制条件，可选") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "难度限制条件，可选值：EASY/MEDIUM/HARD") @RequestParam(required = false) String difficulty) {

        return Result.success(null);
    }

    /**
     * 获取热门题目 - 首页展示推荐题目
     * @param size 返回题目数量，默认6条
     * @return 热门题目列表
     */
    @GetMapping("/popular")  // 处理GET请求
    @Operation(summary = "获取热门题目", description = "获取访问次数最多的热门题目，用于首页推荐展示")  // API描述
    public Result<List<Question>> getPopularQuestions(
            @Parameter(description = "返回题目数量", example = "10") @RequestParam(defaultValue = "6") Integer size) {
        List<Question> questions = questionService.getHotQuestion(size);
        log.info("获取热门题目成功，获取题目数量为：{}，题目为：{}", questions.size(), questions);
        return Result.success(questions);
    }

    /**
     * 刷新热门题目缓存 - 管理员功能
     * 
     * 业务场景：
     * - 系统初始化：首次部署时初始化热门题目数据
     * - 数据重置：清除历史访问记录，重新开始统计
     * - 手动干预：管理员可以强制更新热门题目排名
     * 
     * 技术实现：
     * - 清除缓存：删除Redis中的访问计数数据
     * - 重建缓存：为所有题目设置初始访问计数
     * - 权限控制：仅管理员可操作（前端负责控制）
     * 
     * @return 刷新结果，包含处理的题目数量
     */
    @PostMapping("/popular/refresh")
    @Operation(summary = "刷新热门题目缓存", description = "管理员功能，重置或初始化热门题目的访问计数")
    public Result<Integer> refreshPopularQuestions() {

        return Result.error("刷新热门题目缓存失败");
    }

} 