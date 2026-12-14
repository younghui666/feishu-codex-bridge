package com.laisi.bridge;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * 飞书多 Agent 协作服务的启动入口，仅负责启动 Spring 应用上下文。
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class BridgeApplication {

    /**
     * 启动飞书多 Agent 协作服务。
     *
     * @param args 启动参数
     */
    public static void main(String[] args) {
        SpringApplication.run(BridgeApplication.class, args);
    }
}
