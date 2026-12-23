package com.humbird.single.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.humbird.single.user.entity.UserRole;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface UserRoleMapper extends BaseMapper<UserRole> {

    /**
     * 根据用户id查询角色编码
     * @param userId
     * @return
     */
    @Select("""
            SELECT r.role_code
            FROM humbird_role r
            JOIN humbird_user_role ur ON ur.role_id = r.id
            WHERE ur.user_id = #{userId} AND r.status = 1
            """)
    List<String> selectRoleCodesByUserId(@Param("userId") Long userId);


}
