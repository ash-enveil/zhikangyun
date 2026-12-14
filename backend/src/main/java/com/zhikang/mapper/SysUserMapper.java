package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.SysUser;
import org.apache.ibatis.annotations.Mapper;

/** 系统用户 Mapper，登录时按用户名查一条。 */
@Mapper
public interface SysUserMapper extends BaseMapper<SysUser> {
}
