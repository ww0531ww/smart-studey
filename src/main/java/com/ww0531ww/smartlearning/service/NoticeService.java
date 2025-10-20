package com.ww0531ww.smartlearning.service;

import com.ww0531ww.smartlearning.common.Result;
import com.ww0531ww.smartlearning.entity.Notice;
import com.baomidou.mybatisplus.extension.service.IService;

import java.util.List;

/**
 * 公告服务接口
 */
public interface NoticeService extends IService<Notice> {

    /**
     * 获取所有公告
     * @return 公告列表
     */
    List<Notice> findAll();

    /**
     * 获取启用的公告（前台首页使用）
     * @return 公告列表
     */
    List<Notice> getActiveNotices();

    /**
     * 删除公告
     * @param id
     * @return
     */
    Result<Void> deleteNotice(Long id);

    /**
     * 启用/禁用公告
     * @param id
     * @param isActive
     * @return
     */
    Result<Void> toggleNoticeStatus(Long id, Boolean isActive);

    /**
     * 获取最新的几条公告
     * @param limit
     * @return
     */
    List<Notice> getLatestNotices(int limit);

    /**
     * 根据ID获取公告
     * @param id
     * @return
     */
    Notice findById(Long id);

    /**
     * 添加公告
     * @param notice
     * @return
     */
    Result<Void> addNotice(Notice notice);

    /**
     * 更新公告
     * @param notice
     * @return
     */
    Result<Void> updateNotice(Notice notice);
}