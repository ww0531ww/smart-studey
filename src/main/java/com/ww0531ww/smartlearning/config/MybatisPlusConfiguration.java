package com.ww0531ww.smartlearning.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Configuration;

@Configuration
@MapperScan("com.ww0531ww.smartlearning.mapper")
public class MybatisPlusConfiguration {

}