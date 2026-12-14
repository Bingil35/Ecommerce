package com.example.backend.service;

import com.example.backend.entity.*;
import com.example.backend.exception.ResourceNotFoundException;
import com.example.backend.repository.InventoryRepository;
import com.example.backend.repository.ProductVariantRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {
    @Mock InventoryRepository inventories;
    @Mock ProductVariantRepository variants;
    @Mock NotificationService notifications;
    private InventoryService service;
    private ProductVariant variant;
    private Inventory inventory;

    @BeforeEach
    void setUp() {
        service = new InventoryService(inventories, variants, notifications, 10);
        Product product = new Product();
        product.setId(UUID.randomUUID());
        product.setShopId(UUID.randomUUID());
        product.setName("Kala shirt");
        variant = new ProductVariant();
        ReflectionTestUtils.setField(variant, "id", UUID.randomUUID());
        variant.setProduct(product);
        variant.setSku("SHIRT-L");
        inventory = new Inventory();
        inventory.setVariant(variant);
        inventory.setQuantity(30);
        inventory.setReservedQuantity(5);
        inventory.setSoldQuantity(2);
    }

    @Test
    void missingVariantIsNotFound() {
        assertThatThrownBy(() -> service.getInventory(variant.getId())).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(inventories);
    }

    @Test
    void absentInventoryReturnsZeroStockWithoutCreatingRow() {
        when(variants.findById(variant.getId())).thenReturn(Optional.of(variant));
        var result = service.getInventory(variant.getId());
        assertThat(result.quantity()).isZero();
        assertThat(result.availableQuantity()).isZero();
        assertThat(result.effectiveLowStockThreshold()).isEqualTo(10);
        assertThat(result.lowStock()).isTrue();
        verify(inventories, never()).save(any());
    }

    @Test
    void availableStockNeverBecomesNegative() {
        when(variants.findById(variant.getId())).thenReturn(Optional.of(variant));
        when(inventories.findFirstByVariantId(variant.getId())).thenReturn(Optional.of(inventory));
        inventory.setQuantity(2);
        assertThat(service.getInventory(variant.getId()).availableQuantity()).isZero();
    }

    @Test
    void stockInAddsQuantityWithoutChangingReservationsOrSales() {
        lockInventory();
        var result = service.stockIn(variant.getId(), 7, " Restock ");
        assertThat(result.quantity()).isEqualTo(37);
        assertThat(result.reservedQuantity()).isEqualTo(5);
        assertThat(result.soldQuantity()).isEqualTo(2);
        assertThat(result.availableQuantity()).isEqualTo(32);
        verify(inventories).save(inventory);
        verifyNoInteractions(notifications);
    }

    @Test
    void firstStockInCreatesInventoryWithZeroReservationsAndSales() {
        when(variants.findByIdForUpdate(variant.getId())).thenReturn(Optional.of(variant));
        when(inventories.save(any(Inventory.class))).thenAnswer(call -> call.getArgument(0));
        var result = service.stockIn(variant.getId(), 12, null);
        assertThat(result.quantity()).isEqualTo(12);
        assertThat(result.reservedQuantity()).isZero();
        assertThat(result.soldQuantity()).isZero();
        verify(inventories, times(2)).save(argThat(row -> row.getVariant() == variant));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void rejectsInvalidStockInQuantity(Integer quantity) {
        assertThatThrownBy(() -> service.stockIn(variant.getId(), quantity, null))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(variants, inventories, notifications);
    }

    @Test
    void rejectsOverlongNoteBeforeWriting() {
        assertThatThrownBy(() -> service.stockIn(variant.getId(), 1, "x".repeat(501)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(variants, inventories, notifications);
    }

    @Test
    void stockInAllowsMaximumStockBoundary() {
        lockInventory();
        inventory.setQuantity(99_999_999);
        assertThat(service.stockIn(variant.getId(), 1, null).quantity()).isEqualTo(100_000_000);
    }

    @ParameterizedTest
    @ValueSource(ints = {100_000_000, Integer.MAX_VALUE})
    void rejectsStockInAboveMaximumWithoutIntegerOverflow(int quantity) {
        lockInventory();
        assertThatThrownBy(() -> service.stockIn(variant.getId(), quantity, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(inventory.getQuantity()).isEqualTo(30);
        verify(inventories, never()).save(any());
        verifyNoInteractions(notifications);
    }

    @ParameterizedTest
    @CsvSource(value = {"null,null", "1,20"}, nullValues = "null")
    void adjustmentRequiresExactlyOneQuantityMode(Integer delta, Integer target) {
        assertThatThrownBy(() -> service.adjust(variant.getId(), delta, target, null))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(variants, inventories, notifications);
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 4, 30, 100_000_001})
    void rejectsNegativeReservedUnchangedOrExcessiveAdjustment(int target) {
        lockInventory();
        assertThatThrownBy(() -> service.adjust(variant.getId(), null, target, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(inventory.getQuantity()).isEqualTo(30);
        verify(inventories, never()).save(any());
        verifyNoInteractions(notifications);
    }

    @Test
    void adjustmentAtLowStockBoundaryNotifiesShopOwnerAndAdmin() {
        lockInventory();
        var result = service.adjust(variant.getId(), -15, null, "Damaged stock");
        assertThat(result.quantity()).isEqualTo(15);
        assertThat(result.availableQuantity()).isEqualTo(10);
        assertThat(result.lowStock()).isTrue();
        verify(inventories).save(inventory);
        verify(notifications).notifyShopOwner(eq(variant.getProduct().getShopId()), anyString(),
                contains("10"), eq(NotificationType.SYSTEM), eq(variant.getId()));
        verify(notifications).notifyRole(eq("ADMIN"), anyString(), anyString(),
                eq(NotificationType.SYSTEM), eq(variant.getId()));
    }

    @Test
    void alreadyLowStockDoesNotSendRepeatedNotifications() {
        lockInventory();
        inventory.setQuantity(12);
        assertThat(service.adjust(variant.getId(), null, 5, null).availableQuantity()).isZero();
        verifyNoInteractions(notifications);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0})
    void clearingThresholdRestoresConfiguredDefault(Integer threshold) {
        lockInventory();
        inventory.setLowStockThreshold(3);
        var result = service.setLowStockThreshold(variant.getId(), threshold);
        assertThat(result.lowStockThreshold()).isNull();
        assertThat(result.effectiveLowStockThreshold()).isEqualTo(10);
        assertThat(inventory.getLowStockThreshold()).isZero();
        verify(inventories).save(inventory);
    }

    @Test
    void customThresholdCanTriggerLowStockTransition() {
        lockInventory();
        var result = service.setLowStockThreshold(variant.getId(), 25);
        assertThat(result.effectiveLowStockThreshold()).isEqualTo(25);
        assertThat(result.lowStock()).isTrue();
        verify(notifications).notifyShopOwner(eq(variant.getProduct().getShopId()), anyString(), anyString(),
                eq(NotificationType.SYSTEM), eq(variant.getId()));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 100_000_001})
    void rejectsInvalidThreshold(int threshold) {
        assertThatThrownBy(() -> service.setLowStockThreshold(variant.getId(), threshold))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(variants, inventories, notifications);
    }

    private void lockInventory() {
        when(variants.findByIdForUpdate(variant.getId())).thenReturn(Optional.of(variant));
        when(inventories.findByVariantIdForUpdate(variant.getId())).thenReturn(Optional.of(inventory));
    }
}
