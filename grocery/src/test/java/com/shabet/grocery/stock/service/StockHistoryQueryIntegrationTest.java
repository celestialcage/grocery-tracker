package com.shabet.grocery.stock.service;

import com.shabet.grocery.config.TestcontainersConfiguration;
import com.shabet.grocery.food.domain.Food;
import com.shabet.grocery.food.domain.FoodCategory;
import com.shabet.grocery.food.domain.QuantityType;
import com.shabet.grocery.food.domain.StockUnit;
import com.shabet.grocery.food.repository.FoodRepository;
import com.shabet.grocery.household.domain.Household;
import com.shabet.grocery.household.domain.HouseholdMember;
import com.shabet.grocery.household.domain.HouseholdRole;
import com.shabet.grocery.household.repository.HouseholdMemberRepository;
import com.shabet.grocery.household.repository.HouseholdRepository;
import com.shabet.grocery.stock.domain.*;
import com.shabet.grocery.stock.dto.StockHistoryResponse;
import com.shabet.grocery.stock.repository.FoodStockRepository;
import com.shabet.grocery.stock.repository.StockHistoryRepository;
import com.shabet.grocery.user.domain.User;
import com.shabet.grocery.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public class StockHistoryQueryIntegrationTest {

    @Autowired FoodStockService foodStockService;
    @Autowired HouseholdRepository householdRepository;
    @Autowired UserRepository userRepository;
    @Autowired HouseholdMemberRepository memberRepository;
    @Autowired FoodRepository foodRepository;
    @Autowired StockHistoryRepository stockHistoryRepository;
    @Autowired FoodStockRepository stockRepository;

    private User actor;
    private Household household;
    private Food milk;



    @BeforeEach
    void setUp() {
        actor = createUser();

        household = householdRepository.save(
                new Household("우리집")
        );

        memberRepository.save(
                new HouseholdMember(
                        actor,
                        household,
                        HouseholdRole.OWNER,
                        Instant.now()
                )
        );

        milk = foodRepository.save(
                Food.createSystem(
                        "우유",
                        FoodCategory.DAIRY,
                        QuantityType.VOLUME,
                        StockUnit.ML
                )
        );
    }

    @Test
    @DisplayName("특정 재고의 등록 이력을 조회한다")
    void get_registered_history() {
        // given
        Long stockId = registerMilk();

        // when
        List<StockHistoryResponse> result =
                foodStockService.getHistories(
                        actor.getId(),
                        household.getId(),
                        stockId
                );

        // then
        assertThat(result).hasSize(1);

        StockHistoryResponse history = result.getFirst();

        assertThat(history.historyId()).isNotNull();
        assertThat(history.stockId()).isEqualTo(stockId);
        assertThat(history.actorId()).isEqualTo(actor.getId());

        assertThat(history.type()).isEqualTo(StockHistoryType.REGISTERED);

        assertThat(history.beforeQuantity()).isNull();

        assertThat(history.changeQuantity()).isEqualByComparingTo("650");

        assertThat(history.afterQuantity()).isEqualByComparingTo("650");

        assertThat(history.changeAccuracy()).isEqualTo(QuantityAccuracy.ESTIMATED);
        assertThat(history.afterAccuracy()).isEqualTo(QuantityAccuracy.ESTIMATED);

        assertThat(history.occurredAt()).isNotNull();
        assertThat(history.createdAt()).isNotNull();
    }

    @Test
    @DisplayName("여러 이벤트의 누적 조회")
    void get_multiple_events_history() {
        // given

        // register 650
        Long stockId = foodStockService.register(
                actor.getId(),
                command(household.getId(), milk.getId())
        );

        // open
        foodStockService.open(
                actor.getId(),
                new OpenFoodStockCommand(
                        household.getId(),
                        stockId
                )
        );

        // consume 100
        foodStockService.consume(
                actor.getId(),
                new ConsumeFoodStockCommand(
                        household.getId(),
                        stockId,
                        new BigDecimal("100"),
                        QuantityAccuracy.EXACT
                )
        );

        // discard 50
        foodStockService.discard(
                actor.getId(),
                new DiscardFoodStockCommand(
                        household.getId(),
                        stockId,
                        new BigDecimal("50"),
                        QuantityAccuracy.EXACT
                )
        );

        // adjust 600
        foodStockService.adjust(
                actor.getId(),
                new AdjustFoodStockCommand(
                        household.getId(),
                        stockId,
                        new BigDecimal("600"),
                        QuantityAccuracy.EXACT
                )
        );

        // when
        List<StockHistoryResponse> result =
                foodStockService.getHistories(actor.getId(), household.getId(), stockId);

        // then
        assertThat(result)
                .extracting(StockHistoryResponse::type)
                .containsExactly(
                        StockHistoryType.ADJUSTED,
                        StockHistoryType.DISCARDED,
                        StockHistoryType.CONSUMED,
                        StockHistoryType.OPENED,
                        StockHistoryType.REGISTERED
                );
    }

    @Test
    @DisplayName("개봉 이력의 null 보존")
    void get_open_null_history() {
        // given
        Long stockId = registerMilk();

        foodStockService.open(
                actor.getId(),
                new OpenFoodStockCommand(
                        household.getId(),
                        stockId
                )
        );

        // when
        List<StockHistoryResponse> result =
                foodStockService.getHistories(actor.getId(), household.getId(), stockId);

        StockHistoryResponse opened = result.stream()
                .filter(h -> h.type() == StockHistoryType.OPENED)
                .findFirst()
                .orElseThrow();

        // then
        assertThat(opened.beforeQuantity()).isNull();
        assertThat(opened.changeQuantity()).isNull();
        assertThat(opened.afterQuantity()).isNull();

        assertThat(opened.changeAccuracy()).isNull();
        assertThat(opened.afterAccuracy()).isNull();

    }


    @Test
    @DisplayName("동일 발생 시각의 보조 정렬")
    void get_same_occur_time_order() {
        // given
        Long stockId = registerMilk();

        StockHistory registered = stockHistoryRepository
                .findAllByFoodStock_Id(stockId)
                .getFirst();

        Instant occurredAt = registered.getOccurredAt().plusSeconds(1);

        FoodStock savedStock = stockRepository.findById(stockId).orElseThrow();

        StockHistory history = StockHistory.adjusted(
                savedStock,
                actor,
                new BigDecimal("650"),
                QuantityAccuracy.ESTIMATED,
                occurredAt
        );

        StockHistory history2 = StockHistory.adjusted(
                savedStock,
                actor,
                new BigDecimal("600"),
                QuantityAccuracy.ESTIMATED,
                occurredAt
        );

        StockHistory history3 = StockHistory.adjusted(
                savedStock,
                actor,
                new BigDecimal("550"),
                QuantityAccuracy.ESTIMATED,
                occurredAt
        );

        stockHistoryRepository.save(history);
        stockHistoryRepository.save(history2);
        stockHistoryRepository.save(history3);

        // when
        List<StockHistoryResponse> result =
                foodStockService.getHistories(actor.getId(), household.getId(), stockId);

        // then
        assertThat(result)
                .extracting(StockHistoryResponse::historyId)
                .containsExactly(
                        history3.getId(),
                        history2.getId(),
                        history.getId(),
                        registered.getId()
                );
    }


    @Test
    @DisplayName("동일 가구 내 다른 재고 이력 제외")
    void exclude_other_stock_history_in_household() {
        // given
        Long milkId = registerMilk();
        Long milkId2 = registerMilk();

        // when
        List<StockHistoryResponse> result = foodStockService.getHistories(
                actor.getId(), household.getId(), milkId
        );

        List<StockHistoryResponse> result2 = foodStockService.getHistories(
                actor.getId(), household.getId(), milkId2
        );

        // then - 지난 테스트는 result가 빈 리스트여도 테스트가 통과하므로 단언문 수정
        assertThat(result)
                .extracting(StockHistoryResponse::stockId)
                        .containsExactly(milkId);

        assertThat(result2)
                .extracting(StockHistoryResponse::stockId)
                .containsExactly(milkId2);
    }


    @Test
    @DisplayName("다른 가구의 재고 이력 접근 차단")
    void throw_no_such_element_exception_other_household() {
        // given
        Household otherHousehold = householdRepository.save(
                new Household("딴 집")
        );

        memberRepository.save(
                new HouseholdMember(
                        actor,
                        otherHousehold,
                        HouseholdRole.OWNER,
                        Instant.now()
                )
        );

        Long otherStockId = foodStockService.register(
                actor.getId(), command(otherHousehold.getId(), milk.getId())
        );

        // when & then
        assertThatThrownBy(() ->
                foodStockService.getHistories(
                        actor.getId(), household.getId(), otherStockId
                )
        ).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("가구 비구성원 접근 차단")
    void throw_security_exception() {
        // given
        User outsider = createUser();

        Long milkId = registerMilk();

        // when & then
        assertThatThrownBy(() ->
                foodStockService.getHistories(
                        outsider.getId(), household.getId(), milkId
                )
        ).isInstanceOf(SecurityException.class);
    }

    @Test
    @DisplayName("존재하지 않는 재고 조회")
    void throw_no_such_element_exception_stock() {
        // given
        Long nonexistentId = Long.MAX_VALUE;

        // when & then
        assertThat(stockRepository.existsById(nonexistentId)).isFalse();

        assertThatThrownBy(() ->
                foodStockService.getHistories(
                        actor.getId(), household.getId(), nonexistentId
                )
        ).isInstanceOf(NoSuchElementException.class);
    }

    @Test
    @DisplayName("공유 가구 구성원의 이력 조회")
    void get_other_members_history() {
        // given
        User otherUser = createUser();

        memberRepository.save(
                new HouseholdMember(
                        otherUser,
                        household,
                        HouseholdRole.MEMBER,
                        Instant.now()
                )
        );

        Long milkId = registerMilk();

        // when
        List<StockHistoryResponse> result = foodStockService.getHistories(
                otherUser.getId(), household.getId(), milkId
        );

        List<StockHistoryResponse> history = foodStockService.getHistories(
                actor.getId(), household.getId(), milkId
        );

        // then
        assertThat(result)
                .extracting(StockHistoryResponse::historyId)
                .containsExactly(history.getFirst().historyId());
    }

    @Test
    @DisplayName("소진된 재고의 이력 조회")
    void get_depleted_history() {
        // given
        Long milkId = registerMilk();

        foodStockService.adjust(
                actor.getId(),
                new AdjustFoodStockCommand(
                        household.getId(),
                        milkId,
                        BigDecimal.ZERO,
                        QuantityAccuracy.EXACT
                )
        );

        // when
        List<StockHistoryResponse> result = foodStockService.getHistories(actor.getId(), household.getId(), milkId);

        // then
        assertThat(result).hasSize(2);

        StockHistoryResponse history = result.getFirst();

        assertThat(history.historyId()).isNotNull();
        assertThat(history.stockId()).isEqualTo(milkId);
        assertThat(history.type()).isEqualTo(StockHistoryType.ADJUSTED);
        assertThat(history.afterQuantity()).isEqualByComparingTo(BigDecimal.ZERO);
    }


    // ===== 프라이빗 헬퍼 =====
    private User createUser() {
        return userRepository.save(
                new User(
                        "test-" + UUID.randomUUID() + "@example.com",
                        "test-password",
                        "tester"
                )
        );
    }

    private RegisterFoodStockCommand command(
            Long householdId, Long foodId
    ) {
        return new RegisterFoodStockCommand(
                householdId,
                foodId,
                new BigDecimal("1000"),
                new BigDecimal("650"),
                StockUnit.ML,
                QuantityAccuracy.ESTIMATED,
                LocalDate.of(2026, 11, 16),
                LocalDate.of(2026, 11, 20),
                StorageType.REFRIGERATED,
                AcquisitionType.EXISTING,
                "매일우유",
                "이미 일부 사용한 우유"
        );
    }

    private Long registerMilk() {
        return foodStockService.register(actor.getId(), command(household.getId(), milk.getId()));
    }
}
