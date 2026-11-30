package com.shabet.grocery.stock.dto;

import com.shabet.grocery.stock.domain.FoodStock;
import com.shabet.grocery.stock.domain.QuantityAccuracy;
import com.shabet.grocery.stock.domain.StockHistory;
import com.shabet.grocery.stock.domain.StockHistoryType;
import com.shabet.grocery.user.domain.User;

import java.math.BigDecimal;
import java.time.Instant;

public record StockHistoryResponse(
        Long historyId,
        Long stockId,
        Long actorId,
        StockHistoryType type,

        BigDecimal beforeQuantity,
        BigDecimal changeQuantity,
        BigDecimal afterQuantity,

        QuantityAccuracy changeAccuracy,
        QuantityAccuracy afterAccuracy,

        Instant occurredAt,
        Instant createdAt
) {
    // static from(StockHistory history)
    public static StockHistoryResponse from(StockHistory history) {
        FoodStock stock = history.getFoodStock();
        User actor = history.getActor();

        return new StockHistoryResponse(
                history.getId(),
                stock.getId(),
                actor.getId(),
                history.getType(),

                history.getBeforeQuantity(),
                history.getChangeQuantity(),
                history.getAfterQuantity(),

                history.getChangeAccuracy(),
                history.getAfterAccuracy(),

                history.getOccurredAt(),
                history.getCreatedAt()
        );
    }
}
