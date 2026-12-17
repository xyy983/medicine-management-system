package com.medicine.shared.event;

import java.util.Set;

/**
 * 领域事件：采购入库完成事件（由药师模块发布，任务协作模块监听自动闭环补货/报缺任务）
 */
public record InboundCompletedEvent(Set<Long> medicineIds, String orderNo, Long operatorId) {
}
