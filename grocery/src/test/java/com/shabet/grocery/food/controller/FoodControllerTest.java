package com.shabet.grocery.food.controller;

import com.shabet.grocery.food.domain.FoodCategory;
import com.shabet.grocery.food.domain.FoodSourceType;
import com.shabet.grocery.food.domain.QuantityType;
import com.shabet.grocery.food.domain.StockUnit;
import com.shabet.grocery.food.dto.FoodResponse;
import com.shabet.grocery.food.service.FoodService;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FoodController.class)
@ActiveProfiles("test")
class FoodControllerTest {

    private static final Long USER_ID = 10L;
    private static final Long HOUSEHOLD_ID = 1L;
    private static final String FOODS_URL = "/api/households/{householdId}/foods";


    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    FoodService foodService;

    @Test
    @DisplayName("사용 가능한 식품 목록을 조회한다")
    void get_foods() throws Exception {
        // given
        Long userId = 10L;
        Long householdId = 1L;

        FoodResponse milk = new FoodResponse(
                100L,
                "우유",
                FoodCategory.DAIRY,
                QuantityType.VOLUME,
                StockUnit.ML,
                FoodSourceType.SYSTEM
        );

        given(foodService.findAvailableFoods(userId, householdId))
                .willReturn(List.of(milk));

        // when & then
        mockMvc.perform(
                        get("/api/households/{householdId}/foods", householdId)
                                .header("X-User-Id", userId)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].foodId").value(100))
                .andExpect(jsonPath("$[0].name").value("우유"))
                .andExpect(jsonPath("$[0].category").value("DAIRY"))
                .andExpect(jsonPath("$[0].quantityType").value("VOLUME"))
                .andExpect(jsonPath("$[0].defaultUnit").value("ML"))
                .andExpect(jsonPath("$[0].sourceType").value("SYSTEM"));

        verify(foodService).findAvailableFoods(userId, householdId);
    }

    @Test
    @DisplayName("사용자 정의 식품을 생성한다")
    void create_custom_food() throws Exception {
        // given
        Long userId = 10L;
        Long householdId = 1L;

        given(foodService.createCustomFood(
                userId,
                householdId,
                "저지방 우유",
                FoodCategory.DAIRY,
                QuantityType.VOLUME,
                StockUnit.ML
        )).willReturn(200L);

        String requestBody = """
                {
                    "name": "저지방 우유",
                    "category": "DAIRY",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """;

        // when & then
        mockMvc.perform(
                post("/api/households/{householdId}/foods", householdId)
                        .header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.foodId").value(200));
    }

    @Test
    @DisplayName("식품명이 공백이면 생성 요청을 거부한다")
    void reject_blank_food_name() throws Exception {
        // given
        String requestBody = """
            {
                "name": "   ",
                "category": "DAIRY",
                "quantityType": "VOLUME",
                "defaultUnit": "ML"
            }
            """;

        // when & then
        mockMvc.perform(
                post("/api/households/{householdId}/foods", 1L)
                        .header("X-User-Id", 10L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody)
        )
                .andExpect(status().isBadRequest());

        verifyNoInteractions(foodService);
    }

    // ===== GET =====
    @Test
    @DisplayName("GET 정상 조회 (200 · JSON 필드 · Service 호출 인자)")
    void get_foods_with_valid_request_returns_200_and_food_list() throws Exception {
        // given
        FoodResponse milk = new FoodResponse(
                100L, "우유", FoodCategory.DAIRY, QuantityType.VOLUME, StockUnit.ML, FoodSourceType.SYSTEM
        );
        FoodResponse egg = new FoodResponse(
                101L, "달걀", FoodCategory.DAIRY, QuantityType.COUNT, StockUnit.EA, FoodSourceType.SYSTEM
        );
        given(foodService.findAvailableFoods(USER_ID, HOUSEHOLD_ID))
                .willReturn(List.of(milk, egg));

        // when & then
        mockMvc.perform(
                        get(FOODS_URL, HOUSEHOLD_ID)
                                .header("X-User-Id", USER_ID)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].foodId").value(100))
                .andExpect(jsonPath("$[0].name").value("우유"))
                .andExpect(jsonPath("$[0].category").value("DAIRY"))
                .andExpect(jsonPath("$[0].quantityType").value("VOLUME"))
                .andExpect(jsonPath("$[0].defaultUnit").value("ML"))
                .andExpect(jsonPath("$[0].sourceType").value("SYSTEM"))
                .andExpect(jsonPath("$[1].foodId").value(101))   // 순서도 보장되는지
                .andExpect(jsonPath("$[1].name").value("달걀"));

        verify(foodService).findAvailableFoods(USER_ID, HOUSEHOLD_ID);
    }


    @Test
    @DisplayName("GET 빈 식품 목록 (200 · 빈 배열 [])")
    void get_foods_when_empty_returns_200_and_empty_array() throws Exception {
        // given
        given(foodService.findAvailableFoods(USER_ID, HOUSEHOLD_ID))
                .willReturn(List.of());

        // when & then
        mockMvc.perform(
                        get(FOODS_URL, HOUSEHOLD_ID)
                                .header("X-User-Id", USER_ID)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray()) // null이나 {}가 아니라 []
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("GET 사용자 헤더 누락 (400 · Service 호출 없음)")
    void get_foods_without_user_id_header_returns_400() throws Exception {
        // when & then - .header()를 아예 안 붙임
        mockMvc.perform(get(FOODS_URL, HOUSEHOLD_ID))
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MissingRequestHeaderException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("GET 사용자 헤더 타입 오류 (400 · X-User-Id: abc)")
    void get_foods_with_invalid_user_id_header_type_returns_400() throws Exception {
        mockMvc.perform(get(FOODS_URL, HOUSEHOLD_ID)
                        .header("X-User-Id", "abc")
                )
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentTypeMismatchException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("GET Household ID 타입 오류 (400 · 숫자가 아닌 경로 변수)")
    void get_foods_with_non_numeric_household_id_returns_400() throws Exception {
        mockMvc.perform(
                        get(FOODS_URL, "abc")
                                .header("X-User-Id", USER_ID)
                )
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentTypeMismatchException.class));

        verifyNoInteractions(foodService);
    }

    // ===== POST =====

    @Test
    @DisplayName("POST 정상 생성 (201 · foodId · Service 호출 인자)")
    void create_food_with_valid_request_returns_201_and_food_id() throws Exception {
        // given
        given(foodService.createCustomFood(anyLong(), anyLong(), any(), any(), any(), any()))
                .willReturn(200L);

        String requestBody = """
                {
                    "name": "저지방 우유",
                    "category": "DAIRY",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """;

        // when & then
        postFood(requestBody)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.foodId").value(200));

        // 컨트롤러가 JSON -> 인자로 제대로 옮겨담았는지를 여기서 검증
        verify(foodService).createCustomFood(
                USER_ID,
                HOUSEHOLD_ID,
                "저지방 우유",
                FoodCategory.DAIRY,
                QuantityType.VOLUME,
                StockUnit.ML
        );
    }

    @Test
    @DisplayName("POST 식품명 공백 (400 · @NotBlank)")
    void create_food_with_blank_name_returns_400() throws Exception {
        String requestBody = """
                {
                    "name": "   ",
                    "category": "DAIRY",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """;

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentNotValidException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST 식품명 누락 (400 · @NotBlank)")
    void create_food_without_name_returns_400() throws Exception {
        // "name" 키 자체가 없음 → record 필드에 null 이 들어감
        String requestBody = """
                {
                    "category": "DAIRY",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """;

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentNotValidException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST 식품명 101자 (400 · @Size)")
    void create_food_with_name_exceeding_max_length_returns_400() throws Exception {
        String tooLongName = "가".repeat(101);
        String requestBody = """
                {
                    "name": "%s",
                    "category": "DAIRY",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """.formatted(tooLongName);

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentNotValidException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST category 누락 (400 · @NotNull)")
    void create_food_without_category_returns_400() throws Exception {
        String requestBody = """
                {
                    "name": "저지방 우유",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """;

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentNotValidException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST quantityType 누락 (400 · @NotNull)")
    void create_food_without_quantity_type_returns_400() throws Exception {
        String requestBody = """
                {
                    "name": "저지방 우유",
                    "category": "DAIRY",
                    "defaultUnit": "ML"
                }
                """;

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentNotValidException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST defaultUnit 누락 (400 · @NotNull)")
    void create_food_without_default_unit_returns_400() throws Exception {
        String requestBody = """
                {
                    "name": "저지방 우유",
                    "category": "DAIRY",
                    "quantityType": "VOLUME"
                }
                """;

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(MethodArgumentNotValidException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST 잘못된 Enum 문자열 (400 · JSON 역직렬화 실패)")
    void create_food_with_invalid_enum_value_returns_400() throws Exception {
        String requestBody = """
                {
                    "name": "저지방 우유",
                    "category": "NOT_A_CATEGORY",
                    "quantityType": "VOLUME",
                    "defaultUnit": "ML"
                }
                """;

        postFood(requestBody)
                .andExpect(status().isBadRequest())
                // @Valid 단계까지 가지도 못하고 JSON → 객체 변환에서 실패
                .andExpect(resolvedException(HttpMessageNotReadableException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST Request Body 누락 (400 · 필수 본문 없음)")
    void create_food_without_request_body_returns_400() throws Exception {
        mockMvc.perform(
                        post(FOODS_URL, HOUSEHOLD_ID)
                                .header("X-User-Id", USER_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                        // .content(...) 없음
                )
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(HttpMessageNotReadableException.class));

        verifyNoInteractions(foodService);
    }

    @Test
    @DisplayName("POST 잘못된 JSON 문법 (400 · JSON 파싱 실패)")
    void create_food_with_malformed_json_returns_400() throws Exception {
        // 닫는 중괄호 누락, 마지막 쉼표
        String malformedBody = """
                {
                    "name": "저지방 우유",
                    "category": "DAIRY",
                """;

        postFood(malformedBody)
                .andExpect(status().isBadRequest())
                .andExpect(resolvedException(HttpMessageNotReadableException.class));

        verifyNoInteractions(foodService);
    }

    // ===== 헬퍼 =====

    /** 정상 헤더 + JSON 타입으로 POST 요청을 보낸다 */
    private ResultActions postFood(String body) throws Exception {
        return mockMvc.perform(
                post(FOODS_URL, HOUSEHOLD_ID)
                        .header("X-User-Id", USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
        );
    }

    /** 400의 "원인"이 기대한 예외인지 확인한다 (AssertJ 사용) */
    private static ResultMatcher resolvedException(Class<? extends Exception> type){
        return result -> assertThat(result.getResolvedException()).isInstanceOf(type);
    }
}