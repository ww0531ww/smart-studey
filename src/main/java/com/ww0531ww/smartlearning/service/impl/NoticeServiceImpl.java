package com.ww0531ww.smartlearning.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.ww0531ww.smartlearning.common.Result;
import com.ww0531ww.smartlearning.entity.Notice;
import com.ww0531ww.smartlearning.mapper.NoticeMapper;
import com.ww0531ww.smartlearning.service.NoticeService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 公告服务实现类
 */
@Service
public class NoticeServiceImpl extends ServiceImpl<NoticeMapper, Notice> implements NoticeService {

    /**
     * 获取所有公告
     * @return 公告列表
     */
    @Override
    public List<Notice> findAll() {
        return list();
    }

    /**
     * 获取启用的公告
     * @return 公告列表
     */
    @Override
    public List<Notice> getActiveNotices() {
        return query().eq("is_active", true).list();
    }

    /**
     * 删除公告
     * @param id
     * @return
     */
    @Override
    public Result<Void> deleteNotice(Long id) {
        boolean remove = removeById(id);
        return remove ? Result.success("删除成功") : Result.error("删除失败");
    }

    /**
     * 禁用/启用公告
     * @param id
     * @param isActive
     * @return
     */
    @Override
    public Result<Void> toggleNoticeStatus(Long id, Boolean isActive) {
        UpdateWrapper<Notice> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", id).set("is_active", isActive);
        boolean update = update(updateWrapper);
        return update ? Result.success("修改成功") : Result.error("修改失败");
    }

    /**
     * 获取最新的几条公告
     * @param limit
     * @return
     */
    @Override
    public List<Notice> getLatestNotices(int limit) {
        return query().orderByDesc("update_time").last("limit " + limit).list();
    }

    /**
     * 根据ID获取公告
     * @param id
     * @return
     */
    @Override
    public Notice findById(Long id) {
        return getById(id);
    }

    /**
     * 添加公告
     * @param notice
     * @return
     */
    @Override
    public Result<Void> addNotice(Notice notice) {
        boolean save = save(notice);
        return save ? Result.success("添加成功") : Result.error("添加失败");
    }

    /**
     * 更新公告
     * @param notice
     * @return
     */
    @Override
    public Result<Void> updateNotice(Notice notice) {
        boolean update = updateById(notice);
        return update ? Result.success("更新成功") : Result.error("更新失败");
    }
}