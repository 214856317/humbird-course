package com.humbird.single.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.humbird.single.order.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/** 继承 BaseMapper 即获得 insert/selectById/updateById 等能力，本课零 XML */
@Mapper
public interface OrderMapper extends BaseMapper<Orders> {


    /**
     * 原子条件流转
     * @param id
     * @param fromStatus
     * @param toStatus
     * @return
     */
    @Update("update orders set status = #{toStatus} , update_time = NOW()" +
            " where id = #{id} and status = #{fromStatus}")
    int casStatus(@Param("id")Long id, @Param("fromStatus") int fromStatus, @Param("toStatus") int toStatus);

}
