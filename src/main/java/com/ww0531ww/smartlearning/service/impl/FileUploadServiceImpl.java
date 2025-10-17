package com.ww0531ww.smartlearning.service.impl;

import com.ww0531ww.smartlearning.properties.MinioProperties;
import com.ww0531ww.smartlearning.service.FileUploadService;
import io.minio.*;
import io.minio.errors.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;


@Service
@Slf4j
@RequiredArgsConstructor
public class FileUploadServiceImpl implements FileUploadService {
    private final MinioProperties minioProperties;
    private final MinioClient minioClient;

    /**
     * 文件上传
     * @param path 文件保存路径
     * @param file 文件
     * @return 文件保存路径
     */
    @Override
    public String uploadFile(String path, MultipartFile file) throws ServerException, InsufficientDataException, ErrorResponseException, IOException, NoSuchAlgorithmException, InvalidKeyException, InvalidResponseException, XmlParserException, InternalException {
        // 检查MinIO存储桶是否存在，如果不存在则创建存储桶并设置公共读取策略
        if (!minioClient.bucketExists(BucketExistsArgs.builder().bucket(minioProperties.getBucketName()).build())) {
            // 构造存储桶策略配置，允许所有人读取对象
            String policy = """
                        {
                              "Statement" : [ {
                                "Action" : "s3:GetObject",
                                "Effect" : "Allow",
                                "Principal" : "*",
                                "Resource" : "arn:aws:s3:::%s/*"
                              } ],
                              "Version" : "2012-10-17"
                        }
                    """.formatted(minioProperties.getBucketName());

            // 创建新的存储桶
            minioClient.makeBucket(MakeBucketArgs.builder().bucket(minioProperties.getBucketName()).build());

            // 为存储桶设置访问策略
            minioClient.setBucketPolicy(SetBucketPolicyArgs.builder()
                    .bucket(minioProperties.getBucketName())
                    .config(policy)
                    .build());
        }
        String objectName = path + "/" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")) +
                "/" + UUID.randomUUID().toString().replace("-", "") +
                "_" + file.getOriginalFilename();
        // 上传文件
        minioClient.putObject(PutObjectArgs.builder()
                .bucket(minioProperties.getBucketName()) // 存储桶名称
                .contentType(file.getContentType()) // 文件内容类型
                .object(objectName) // 存储时文件名
                /*
                  参数1：文件输入流
                  参数2：文件大小
                  参数3：是否切割文件，转换为多线程分片上传 -1：表示由minio判断切割以及切割的块大小
                 */
                .stream(file.getInputStream(), file.getSize(), -1)
                .build());
        // 返回访问文件路径
        String url = String.join("/", minioProperties.getEndpoint(), minioProperties.getBucketName(), objectName);
        log.info("文件上传成功，访问路径：{}", url);
        return url;
    }
}
