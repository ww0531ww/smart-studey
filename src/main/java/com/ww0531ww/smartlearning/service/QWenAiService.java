package com.ww0531ww.smartlearning.service;


import com.ww0531ww.smartlearning.entity.Question;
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

    /**
     * 构建智能批改的提示词
     * @param question
     * @param userAnswer
     * @param maxScore
     * @return
     */
    String buildGradingPrompt(Question question, String userAnswer, Integer maxScore);

    /**
     * 构建智能点评的提示词
     * @param totalScore
     * @param maxScore
     * @param questionCount
     * @param correctCount
     * @return
     */
    String buildSummaryPrompt(Integer totalScore, Integer maxScore, Integer questionCount, Integer correctCount);
} 