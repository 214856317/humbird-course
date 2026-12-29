package com.humbird.single.pay.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.humbird.single.pay.entity.PaymentRecord;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PaymentRecordMapper extends BaseMapper<PaymentRecord> {
}
