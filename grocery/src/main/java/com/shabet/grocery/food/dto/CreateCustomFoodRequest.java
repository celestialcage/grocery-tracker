package com.shabet.grocery.food.dto;

import com.shabet.grocery.food.domain.FoodCategory;
import com.shabet.grocery.food.domain.QuantityType;
import com.shabet.grocery.food.domain.StockUnit;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateCustomFoodRequest(

        @NotBlank
        @Size(max = 100)
        String name,

        @NotNull
        FoodCategory category,

        @NotNull
        QuantityType quantityType,

        @NotNull
        StockUnit defaultUnit
) {}
