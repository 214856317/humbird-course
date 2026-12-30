package com.humbird.fulfillment.rider.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;

import com.humbird.fulfillment.rider.entity.DeliveryOrder;
import com.humbird.fulfillment.rider.enums.DeliveryStatus;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

/** 继承 BaseMapper 即获得 insert/selectById/updateById 等能力，本课零 XML */
@Mapper
public interface DeliveryOrderMapper extends BaseMapper<DeliveryOrder> {

    /**
     * 乐观锁抢单（第一道卡）：判定与署名进同一条 SQL，影响行数 = 胜负判定。
     * 防一单两骑手与防超卖同款思想——只有"待接单（status=0）"的池记录才允许署名；
     * 两骑手并发，数据库行锁排队，先到者改走，后到者 0 行（手慢了）。
     * 注意表名是 delivery_order；SQL 里的状态值用 DeliveryStatus 的编译期常量拼接，
     * 不裸写数字（@Update 注解值要求编译期常量，枚举 .getCode() 进不了注解）。
     */
    @Update("UPDATE delivery_order SET rider_id = #{riderId}, rider_name = #{riderName}, "
            + "rider_phone = #{riderPhone}, status = " + DeliveryStatus.CLAIMED_CODE + ", dispatch_time = NOW() "
            + "WHERE order_id = #{orderId} AND status = " + DeliveryStatus.PENDING_CLAIM_CODE)
    int claimPool(@Param("orderId") Long orderId,
                  @Param("riderId") Long riderId,
                  @Param("riderName") String riderName,
                  @Param("riderPhone") String riderPhone);
}
