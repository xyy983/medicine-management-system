package com.medicine;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 模块名称：医药管理系统主启动类
 * 模块功能：引导并启动 Spring Boot 应用程序，扫描 Mapper 接口
 */
@SpringBootApplication
@MapperScan("com.medicine.**.mapper")
public class MedicineApplication {

    public static void main(String[] args) {
        SpringApplication.run(MedicineApplication.class, args);
    }
}
