package com.ww0531ww.smartlearning.service.impl;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.ww0531ww.smartlearning.common.Result;
import com.ww0531ww.smartlearning.entity.Banner;
import com.ww0531ww.smartlearning.mapper.BannerMapper;
import com.ww0531ww.smartlearning.service.BannerService;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.minio.errors.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * 轮播图服务实现类
 */
@Service
@RequiredArgsConstructor
public class BannerServiceImpl extends ServiceImpl<BannerMapper, Banner> implements BannerService {
    private final FileUploadServiceImpl fileUploadService;

    /**
     * 查询所有轮播图
     * @return 轮播图列表
     */
    @Override
    public List<Banner> findAll() {
        return query().orderByAsc("sort_order").list();
    }

    /**
     * 查询所有启用的轮播图
     * @return 轮播图列表
     */
    @Override
    public List<Banner> findActive() {
        return query().eq("is_active", true).orderByAsc("sort_order").list();
    }

    /**
     * 启用或禁用轮播图
     * @param id 轮播图ID
     * @param isActive 是否启用
     * @return 操作结果
     */
    @Override
    public Result<Void> toggleBannerStatus(Long id, Boolean isActive) {
        UpdateWrapper<Banner> updateWrapper = new UpdateWrapper<>();
        updateWrapper.eq("id", id).set("is_active", isActive);
        boolean update = update(updateWrapper);
        return update ? Result.success("更新成功") : Result.error("更新失败");
    }

    /**
     * 删除轮播图
     * @param id 轮播图ID
     * @return 操作结果
     */
    @Override
    public Result<Void> deleteById(Long id) {
        boolean b = removeById(id);
        return b ? Result.success("删除成功") : Result.error("删除失败");
    }

    /**
     * 根据ID查询轮播图
     * @param id 轮播图ID
     * @return 轮播图对象
     */
    @Override
    public Banner findById(Long id) {
        return getById(id);
    }

    /**
     * 上传轮播图图片
     * @param file 图片文件
     * @return 图片URL
     */
    @Override
    public String uploadBannerImage(MultipartFile file) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {
        if (file.isEmpty()) {
            throw new RuntimeException("上传轮播图文件为空！");
        }
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image")) {
            throw new RuntimeException("上传轮播图文件格式错误！");
        }
        return fileUploadService.uploadFile("banners", file);
    }

    /**
     * 添加轮播图
     * @param banner 轮播图对象
     * @return 操作结果
     */
    @Override
    public Result<Void> saveBanner(Banner banner) {
        boolean save = save(banner);
        return save ? Result.success("添加成功") : Result.error("添加失败");
    }

    /**
     * 更新轮播图
     * @param banner 轮播图对象
     * @return 操作结果
     */
    @Override
    public Result<Void> updateBanner(Banner banner) {
        boolean update = updateById(banner);
        return update ? Result.success("更新成功") : Result.error("更新失败");
    }
}