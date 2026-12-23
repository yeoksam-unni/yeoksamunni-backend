package com.yeoksamunni.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

// @Async(메일 발송), @Scheduled(지난 데이터 정리) 켜기
@Configuration
@EnableAsync
@EnableScheduling
public class TaskConfig {
}
