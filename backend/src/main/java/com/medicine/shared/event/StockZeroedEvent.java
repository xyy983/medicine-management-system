package com.medicine.shared.event;

/**
 * 领域事件：库存批次清零事件（由药师模块发布，任务协作模块监听自动闭环下架任务）
 */
public record StockZeroedEvent(Long batchId, Long operatorId, String handleNote) {
}
