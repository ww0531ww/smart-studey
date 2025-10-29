package com.ww0531ww.smartlearning.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.ww0531ww.smartlearning.entity.PaperQuestion;
import com.ww0531ww.smartlearning.mapper.PaperQuestionMapper;
import com.ww0531ww.smartlearning.service.PaperQuestionService;
import org.springframework.stereotype.Service;

@Service
public class PaperQuestionServiceImpl extends ServiceImpl<PaperQuestionMapper, PaperQuestion> implements PaperQuestionService {
}
