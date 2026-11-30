package com.shabet.grocery.food.dto;

import com.shabet.grocery.food.domain.*;

public record FoodResponse(
        Long foodId,
        String name,
        FoodCategory category,
        QuantityType quantityType,
        StockUnit defaultUnit,
        FoodSourceType sourceType
) {
    // static from(Food food)
    public static FoodResponse from(Food food) {
        return new FoodResponse(
                food.getId(),
                food.getName(),
                food.getCategory(),
                food.getQuantityType(),
                food.getDefaultUnit(),
                food.getSourceType()
        );
    }
}
