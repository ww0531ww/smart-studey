package com.ww0531ww.smartlearning.service;


import com.ww0531ww.smartlearning.vo.AiGenerateRequestVo;

/**
 * 千问 AI服务接口
 * 用于调用千问 API生成题目
 */
public interface QWenAiService {

    /**
     * 构建智能生成题目的提示
     * @param request
     * @return
     */
    String buildPrompt(AiGenerateRequestVo request);

    /**
     * 调用千问大语言模型的接口
     * @param prompt
     * @return
     */
    String callLLM(String prompt) throws InterruptedException;
} 