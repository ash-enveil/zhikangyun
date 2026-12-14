package com.zhikang;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * 智康云后端启动类。
 *
 * @MapperScan 指定 Mapper 接口所在包，省去每个 Mapper 上写 @Mapper 的麻烦。
 */
@SpringBootApplication
@MapperScan("com.zhikang.mapper")
public class ZhikangApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext ctx = SpringApplication.run(ZhikangApplication.class, args);
        // 端口来自 SERVER_PORT / spring.profiles，启动横幅跟随实际端口，避免打印错的地址
        String port = ctx.getEnvironment().getProperty("local.server.port",
                ctx.getEnvironment().getProperty("server.port", "8080"));
        System.out.println("""
                ====================================================
                  智康云后端启动成功: http://localhost:%s
                  健康检查: http://localhost:%s/api/common/health
                ====================================================""".formatted(port, port));
    }
}
