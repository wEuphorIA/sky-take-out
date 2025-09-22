package com.sky.mapper;

import com.sky.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
 @author Euphoria
 @version 1.0
 @description: TODO
 @date 2025/9/6 下午3:14 */
@Mapper
public interface UserMapper {

    @Select("select * from user where openid = #{openid}")
    User getOpenid(String openid);


    void insert(User user);

    @Select("select * from user where id = #{userId}")
    User getById(Long userId);

    Integer countByMap(Map map);
}
