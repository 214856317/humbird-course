package com.humbird.fulfillment.rider.service;


import com.humbird.fulfillment.rider.entity.DeliveryOrder;
import com.humbird.fulfillment.rider.enums.DeliveryStatus;
import com.humbird.fulfillment.rider.mapper.DeliveryOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

/**
 * DeliveryPoolApi 的单体默认实现：包一层骑手域自己的 Mapper，同进程直写。
 * 拆分后这个类换成对 rider-service 内部 API 的远程调用，接口签名不变。
 */
@Slf4j
@Service
public class DeliveryPoolApiImpl implements DeliveryPoolApi {

    private final DeliveryOrderMapper deliveryOrderMapper;

    public DeliveryPoolApiImpl(DeliveryOrderMapper deliveryOrderMapper) {
        this.deliveryOrderMapper = deliveryOrderMapper;
    }

    @Override
    public void dropIntoPool(Long orderId, String pickupAddress, String receiveAddress) {
        DeliveryOrder pool = new DeliveryOrder();
        pool.setOrderId(orderId);
        pool.setRiderId(null);                 // 待接单：骑手署名发生在抢单那一刻
        pool.setRiderName("");
        pool.setRiderPhone("");
        pool.setStatus(DeliveryStatus.PENDING_CLAIM.getCode());
        pool.setPickupAddress(pickupAddress);
        pool.setReceiveAddress(receiveAddress);
        try {
            deliveryOrderMapper.insert(pool);
        } catch (DuplicateKeyException e) {
            // 幂等吸收：uk_order 撞唯一键 = 池里已有这条配送单（重复出餐/并发落池），不重复插
            log.info("[出餐落池] 配送单已存在，按幂等跳过：orderId={}", orderId);
        }
    }
}
