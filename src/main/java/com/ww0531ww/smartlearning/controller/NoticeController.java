package com.ww0531ww.smartlearning.controller;

import com.ww0531ww.smartlearning.common.Result;
import com.ww0531ww.smartlearning.entity.Notice;
import com.ww0531ww.smartlearning.service.NoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 公告控制器 - 处理系统公告管理相关的HTTP请求
 * 包括公告的增删改查、状态管理、前台展示等功能
 */
@Slf4j
@RestController  // REST控制器，返回JSON数据
@RequestMapping("/api/notices")  // 公告API路径前缀
@RequiredArgsConstructor
@CrossOrigin  // 允许跨域访问
@Tag(name = "公告管理", description = "系统公告相关操作，包括公告发布、编辑、删除、状态管理等功能")  // Swagger API分组
public class NoticeController {

    private final NoticeService noticeService;
    
    /**
     * 获取启用的公告（前台首页使用）
     * @return 公告列表
     */
    @GetMapping("/active")  // 处理GET请求
    @Operation(summary = "获取启用的公告", description = "获取状态为启用的公告列表，供前台首页展示使用")  // API描述
    public Result<List<Notice>> getActiveNotices() {
        List<Notice> list = noticeService.getActiveNotices();
        log.info("获取启用的公告列表：{}", list);
        return Result.success(list);
    }
    
    /**
     * 获取最新的几条公告（前台首页使用）
     * @param limit 限制数量，默认5条
     * @return 公告列表
     */
    @GetMapping("/latest")  // 处理GET请求
    @Operation(summary = "获取最新公告", description = "获取最新发布的公告列表，用于首页推荐展示")  // API描述
    public Result<List<Notice>> getLatestNotices(
            @Parameter(description = "限制数量", example = "5") @RequestParam(defaultValue = "5") int limit) {
        List<Notice> list = noticeService.getLatestNotices(limit);
        log.info("获取最新公告列表：{}", list);
        return Result.success(list);
    }
    
    /**
     * 获取所有公告（管理后台使用）
     * @return 公告列表
     */
    @GetMapping("/list")  // 处理GET请求
    @Operation(summary = "获取所有公告", description = "获取所有公告列表，包括启用和禁用的，供管理后台使用")  // API描述
    public Result<List<Notice>> getAllNotices() {
        List<Notice> list = noticeService.findAll();
        log.info("获取公告列表：{}", list);
        return Result.success(list);
    }
    
    /**
     * 根据ID获取公告
     * @param id 公告ID
     * @return 公告详情
     */
    @GetMapping("/{id}")  // 处理GET请求
    @Operation(summary = "根据ID获取公告", description = "根据公告ID获取单个公告的详细信息")  // API描述
    public Result<Notice> getNoticeById(
            @Parameter(description = "公告ID") @PathVariable Long id) {
        Notice notice = noticeService.findById(id);
        log.info("获取id={}的公告详情：{}", id, notice);
        return Result.success(notice);
    }
    
    /**
     * 添加公告
     * @param notice 公告对象
     * @return 操作结果
     */
    @PostMapping("/add")  // 处理POST请求
    @Operation(summary = "发布新公告", description = "创建并发布新的系统公告")  // API描述
    public Result<Void> addNotice(@RequestBody Notice notice) {
        Result<Void> result = noticeService.addNotice(notice);
        log.info("添加新的公告：{}", result.getMessage());
        return result;
    }
    
    /**
     * 更新公告
     * @param notice 公告对象
     * @return 操作结果
     */
    @PutMapping("/update")  // 处理PUT请求
    @Operation(summary = "更新公告信息", description = "修改公告的内容、标题、类型等信息")  // API描述
    public Result<Void> updateNotice(@RequestBody Notice notice) {
        Result<Void> result = noticeService.updateNotice(notice);
        log.info("更新id={}的公告：{}", notice.getId(), result.getMessage());
        return result;
    }
    
    /**
     * 删除公告
     * @param id 公告ID
     * @return 操作结果
     */
    @DeleteMapping("/delete/{id}")  // 处理DELETE请求
    @Operation(summary = "删除公告", description = "根据ID删除指定的公告")  // API描述
    public Result<Void> deleteNotice(
            @Parameter(description = "公告ID") @PathVariable Long id) {
        Result<Void> result = noticeService.deleteNotice(id);
        log.info("删除id={}的公告：{}", id, result.getMessage());
        return result;
    }
    
    /**
     * 启用/禁用公告
     * @param id 公告ID
     * @param isActive 是否启用
     * @return 操作结果
     */
    @PutMapping("/toggle/{id}")  // 处理PUT请求
    @Operation(summary = "切换公告状态", description = "启用或禁用指定的公告，禁用后不会在前台显示")  // API描述
    public Result<Void> toggleNoticeStatus(
            @Parameter(description = "公告ID") @PathVariable Long id, 
            @Parameter(description = "是否启用，true为启用，false为禁用") @RequestParam Boolean isActive) {
        Result<Void> result = noticeService.toggleNoticeStatus(id, isActive);
        log.info("切换id={}的公告状态为：{}", id, isActive ? "启用" : "禁用");
        return result;
    }
} 