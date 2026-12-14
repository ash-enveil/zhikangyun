package com.zhikang.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * <p>关键：分页插件必须注册成 @Bean，否则 selectPage 查出来永远是全部数据。
 * 课程 10-22 讲分页时反复强调的就是这一步。
 */
@Slf4j
@Configuration
public class MyBatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        log.info("MyBatisPlusConfig.mybatisPlusInterceptor - 注册分页拦截器");
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // DbType 显式写成 MYSQL，避免插件自己去猜方言
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }
}
