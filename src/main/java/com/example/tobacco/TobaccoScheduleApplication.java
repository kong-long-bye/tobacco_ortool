package com.example.tobacco;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 制丝生产排班计划生成系统后端启动类。
 */
@SpringBootApplication
public class TobaccoScheduleApplication {

    /**
     * Spring Boot 程序入口。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        // 启动后端服务。
        SpringApplication.run(TobaccoScheduleApplication.class, args);
    }
}
