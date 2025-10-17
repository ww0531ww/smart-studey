package com.ww0531ww.smartlearning.service;

import com.ww0531ww.smartlearning.common.Result;
import com.ww0531ww.smartlearning.entity.Banner;
import com.baomidou.mybatisplus.extension.service.IService;
import io.minio.errors.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * 轮播图服务接口
 */
public interface BannerService extends IService<Banner> {

    /**
     * 查询所有轮播图
     * @return 轮播图列表
     */
    List<Banner> findAll();

    /**
     * 查询所有启用的轮播图
     * @return 轮播图列表
     */
    List<Banner> findActive();

    /**
     * 启用/禁用轮播图
     * @param id 轮播图id
     * @param isActive 启用/禁用
     * @return 启用/禁用结果
     */
    Result<Void> toggleBannerStatus(Long id, Boolean isActive);

    /**
     * 删除轮播图
     * @param id 轮播图id
     * @return 删除结果
     */
    Result<Void> deleteById(Long id);

    /**
     * 根据id查询轮播图
     * @param id 轮播图id
     * @return 轮播图
     */
    Banner findById(Long id);

    /**
     * 上传轮播图图片
     *
     * @param file 图片文件
     * @return 图片URL
     */
    String uploadBannerImage(MultipartFile file) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException;

    /**
     * 添加轮播图
     * @param banner 轮播图
     * @return 保存结果
     */
    Result<Void> saveBanner(Banner banner);

    /**
     * 更新轮播图
     * @param banner 轮播图
     * @return 修改结果
     */
    Result<Void> updateBanner(Banner banner);
}