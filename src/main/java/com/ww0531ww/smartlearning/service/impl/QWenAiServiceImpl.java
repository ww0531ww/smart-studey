package com.ww0531ww.smartlearning.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.ww0531ww.smartlearning.entity.Question;
import com.ww0531ww.smartlearning.properties.QWenApiProperties;
import com.ww0531ww.smartlearning.service.QWenAiService;
import com.ww0531ww.smartlearning.vo.AiGenerateRequestVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.*;

/**
 * Kimi AI服务实现类
 * 调用Kimi API智能生成题目
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QWenAiServiceImpl implements QWenAiService {

    private final WebClient webClient;
    private final QWenApiProperties qWenApiProperties;

    /**
     * 构建智能生成题目的提示
     * @param request
     * @return
     */
    @Override
    public String buildPrompt(AiGenerateRequestVo request) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("请为我生成").append(request.getCount()).append("道关于【")
                .append(request.getTopic()).append("】的题目。\n\n");

        prompt.append("要求：\n");

        // 题目类型要求
        if (request.getTypes() != null && !request.getTypes().isEmpty()) {
            List<String> typeList = Arrays.asList(request.getTypes().split(","));
            prompt.append("- 题目类型：");
            for (String type : typeList) {
                switch (type.trim()) {
                    case "CHOICE":
                        prompt.append("选择题");
                        if (request.getIncludeMultiple() != null && request.getIncludeMultiple()) {
                            prompt.append("(包含单选和多选)");
                        }
                        prompt.append(" ");
                        break;
                    case "JUDGE":
                        prompt.append("判断题（**重要：确保正确答案和错误答案的数量大致平衡，不要全部都是正确或错误**） ");
                        break;
                    case "TEXT":
                        prompt.append("简答题 ");
                        break;
                }
            }
            prompt.append("\n");
        }

        // 难度要求
        if (request.getDifficulty() != null) {
            String difficultyText = switch (request.getDifficulty()) {
                case "EASY" -> "简单";
                case "MEDIUM" -> "中等";
                case "HARD" -> "困难";
                default -> "中等";
            };
            prompt.append("- 难度等级：").append(difficultyText).append("\n");
        }

        // 额外要求
        if (request.getRequirements() != null && !request.getRequirements().isEmpty()) {
            prompt.append("- 特殊要求：").append(request.getRequirements()).append("\n");
        }

        // 判断题特别要求
        if (request.getTypes() != null && request.getTypes().contains("JUDGE")) {
            prompt.append("- **判断题特别要求**：\n");
            prompt.append("  * 确保生成的判断题中，正确答案(TRUE)和错误答案(FALSE)的数量尽量平衡\n");
            prompt.append("  * 不要所有判断题都是正确的或都是错误的\n");
            prompt.append("  * 错误的陈述应该是常见的误解或容易混淆的概念\n");
            prompt.append("  * 正确的陈述应该是重要的基础知识点\n");
        }

        prompt.append("\n请严格按照以下JSON格式返回，不要包含任何其他文字：\n");
        prompt.append("```json\n");
        prompt.append("{\n");
        prompt.append("  \"questions\": [\n");
        prompt.append("    {\n");
        prompt.append("      \"title\": \"题目内容\",\n");
        prompt.append("      \"type\": \"CHOICE|JUDGE|TEXT\",\n");
        prompt.append("      \"multi\": true/false,\n");
        prompt.append("      \"difficulty\": \"EASY|MEDIUM|HARD\",\n");
        prompt.append("      \"score\": 5,\n");
        prompt.append("      \"choices\": [\n");
        prompt.append("        {\"content\": \"选项内容\", \"isCorrect\": true/false, \"sort\": 1}\n");
        prompt.append("      ],\n");
        prompt.append("      \"answer\": \"TRUE或FALSE(判断题专用)|文本答案(简答题专用)\",\n");
        prompt.append("      \"analysis\": \"题目解析\"\n");
        prompt.append("    }\n");
        prompt.append("  ]\n");
        prompt.append("}\n");
        prompt.append("```\n\n");

        prompt.append("注意：\n");
        prompt.append("1. 选择题必须有choices数组，判断题和简答题设置answer字段\n");
        prompt.append("2. 多选题的multi字段设为true，单选题设为false\n");
        prompt.append("3. **判断题的answer字段只能是\"TRUE\"或\"FALSE\"，请确保答案分布合理**\n");
        prompt.append("4. 每道题都要有详细的解析\n");
        prompt.append("5. 题目要有实际价值，贴近实际应用场景\n");
        prompt.append("6. 严格按照JSON格式返回，确保可以正确解析\n");

        // 如果只生成判断题，额外强调答案平衡
        if (request.getTypes() != null && request.getTypes().equals("JUDGE") && request.getCount() > 1) {
            prompt.append("7. **判断题答案分布要求**：在").append(request.getCount()).append("道判断题中，");
            int halfCount = request.getCount() / 2;
            if (request.getCount() % 2 == 0) {
                prompt.append("请生成").append(halfCount).append("道正确(TRUE)和").append(halfCount).append("道错误(FALSE)的题目");
            } else {
                prompt.append("请生成约").append(halfCount).append("-").append(halfCount + 1).append("道正确(TRUE)和约").append(halfCount).append("-").append(halfCount + 1).append("道错误(FALSE)的题目");
            }
        }

        return prompt.toString();
    }

    /**
     * 调用千问大模型
     * @param prompt
     * @return
     */
    @Override
    public String callLLM(String prompt) throws InterruptedException {
        // 定义重试次数，允许重试
        int tries = 3;
        for (int i = 1; i <= tries; i++) {
            try {
                // 构建请求体,指定了请求体为json格式，这里会将Map帮我们转成json
                Map<String, Object> requestBody = new HashMap<>();
                // 指定模型名称，温度
                requestBody.put("model", qWenApiProperties.getModelName());
                requestBody.put("temperature", qWenApiProperties.getTemperature());
                // 构建消息，数组类型
                List<Map<String, Object>> messages = new ArrayList<>();
                Map<String, Object> userRole = new HashMap<>();
                userRole.put("role", "user");
                userRole.put("content", prompt);
                messages.add(userRole);
                requestBody.put("messages", messages);
                // 发送请求
                String response = webClient.post()
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(String.class)
                        .block();
                // 解析响应
                JSONObject jsonObject = JSONObject.parseObject(response);
                if (ObjectUtils.isEmpty(jsonObject)) {
                    throw new RuntimeException("响应体为空！");
                }
                // 如果有错误，则抛出异常
                if (jsonObject.containsKey("error")) {
                    throw new RuntimeException(jsonObject.getJSONObject("error").getString("message"));
                }
                String content = jsonObject.getJSONArray("choices").getJSONObject(0)
                        .getJSONObject("message").getString("content");
                if (content == null) {
                    throw new RuntimeException("千问大模型生成的内容为空！");
                }
                return content;
            } catch (Exception e) {
                // 记录错误
                log.error("第{}调用千问大模型失败: {}", i, e.getMessage());
                // 如果是最后一次尝试，则抛出异常
                if (i == tries) {
                    throw new RuntimeException("调用千问大模型%s次，全部失败！".formatted(tries));
                }
                // 休眠1秒，避免是因为限速问题导致的错误
                Thread.sleep(1000);
            }
        }
        // 让编译器不报错
        throw new RuntimeException("业务逻辑有误！");
    }

    /**
     * 构建判卷提示
     */
    @Override
    public String buildGradingPrompt(Question question, String userAnswer, Integer maxScore) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("你是一名专业的考试阅卷老师，请对以下题目进行判卷：\n\n");

        prompt.append("【题目信息】\n");
        prompt.append("题型：").append(getQuestionTypeText(question.getType())).append("\n");
        prompt.append("题目：").append(question.getTitle()).append("\n");
        prompt.append("标准答案：").append(question.getAnswer().getAnswer()).append("\n");
        prompt.append("满分：").append(maxScore).append("分\n\n");

        prompt.append("【学生答案】\n");
        prompt.append(userAnswer.trim().isEmpty() ? "（未作答）" : userAnswer).append("\n\n");

        prompt.append("【判卷要求】\n");
        if ("CHOICE".equals(question.getType()) || "JUDGE".equals(question.getType())) {
            prompt.append("- 客观题：答案完全正确得满分，答案错误得0分\n");
        } else if ("TEXT".equals(question.getType())) {
            prompt.append("- 主观题：根据答案的准确性、完整性、逻辑性进行评分\n");
            prompt.append("- 答案要点正确且完整：80-100%分数\n");
            prompt.append("- 答案基本正确但不够完整：60-80%分数\n");
            prompt.append("- 答案部分正确：30-60%分数\n");
            prompt.append("- 答案完全错误或未作答：0分\n");
        }

        prompt.append("\n请按以下JSON格式返回判卷结果：\n");
        prompt.append("{\n");
        prompt.append("  \"score\": 实际得分(整数),\n");
        prompt.append("  \"feedback\": \"具体的评价反馈(50字以内)\",\n");
        prompt.append("  \"reason\": \"扣分原因或得分依据(30字以内)\"\n");
        prompt.append("}");

        return prompt.toString();
    }


    /**
     * 构建点评提示
     */
    @Override
    public String buildSummaryPrompt(Integer totalScore, Integer maxScore, Integer questionCount, Integer correctCount) {
        double percentage = (double) totalScore / maxScore * 100;

        return "你是一名资深的教育专家，请为学生的考试表现提供专业的总评和学习建议：\n\n" +
                "【考试成绩】\n" +
                "总得分：" + totalScore + "/" + maxScore + "分\n" +
                "得分率：" + String.format("%.1f", percentage) + "%\n" +
                "题目总数：" + questionCount + "道\n" +
                "答对题数：" + correctCount + "道\n\n" +
                "【要求】\n" +
                "请提供一份150字左右的考试总评，包括：\n" +
                "1. 对本次考试表现的客观评价\n" +
                "2. 指出优势和不足之处\n" +
                "3. 提供具体的学习建议和改进方向\n" +
                "4. 给予鼓励和激励\n\n" +
                "请直接返回总评内容，无需特殊格式：";
    }

    /**
     * 获取题目类型文本
     */
    private String getQuestionTypeText(String type) {
        Map<String, String> typeMap = new HashMap<>();
        typeMap.put("CHOICE", "选择题");
        typeMap.put("JUDGE", "判断题");
        typeMap.put("TEXT", "简答题");
        return typeMap.getOrDefault(type, "未知题型");
    }
}