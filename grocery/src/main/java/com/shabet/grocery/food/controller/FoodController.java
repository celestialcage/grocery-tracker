package com.shabet.grocery.food.controller;

import com.shabet.grocery.food.dto.CreateCustomFoodRequest;
import com.shabet.grocery.food.dto.CreateFoodResponse;
import com.shabet.grocery.food.dto.FoodResponse;
import com.shabet.grocery.food.service.FoodService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/households/{householdId}/foods")
@Profile({"local", "test"})
public class FoodController {

    private final FoodService foodService;

    @GetMapping
    public ResponseEntity<List<FoodResponse>> getFoods(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable("householdId") Long householdId
    ) {
        return ResponseEntity.ok(
                foodService.findAvailableFoods(
                        userId,
                        householdId
                )
        );
    }

    @PostMapping
    public ResponseEntity<CreateFoodResponse> createFood(
            @RequestHeader("X-User-Id") Long userId,
            @PathVariable("householdId") Long householdId,
            @Valid @RequestBody CreateCustomFoodRequest request
            ) {
        // 1. foodService.createCustomFood() 호출
        Long createdFoodId = foodService.createCustomFood(
                userId,
                householdId,
                request.name(),
                request.category(),
                request.quantityType(),
                request.defaultUnit()
        );

        // 2. 생성된 foodId를 반환용 DTO로 변환
        var response = new CreateFoodResponse(createdFoodId);

        // 3. HTTP 201 Created 응답 반환
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
