package com.example.backend.service;

import com.example.backend.dto.request.AddToCartRequest;
import com.example.backend.dto.request.UpdateCartItemRequest;
import com.example.backend.entity.*;
import com.example.backend.exception.ResourceNotFoundException;
import com.example.backend.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    private static final String EMAIL = "buyer@example.com";
    @Mock UserRepository users;
    @Mock CartRepository carts;
    @Mock SubCartRepository subCarts;
    @Mock CartDetailRepository details;
    @Mock ProductRepository products;
    @Mock ProductVariantRepository variants;
    @Mock InventoryRepository inventories;
    @Mock VariantOptionValueRepository options;
    @Mock ShopRepository shops;
    @InjectMocks CartService service;
    private User user;
    private Shop shop;
    private Product product;
    private ProductVariant variant;
    private Cart cart;
    private SubCart subCart;
    private Inventory inventory;
    private AddToCartRequest request;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(UUID.randomUUID());
        user.setStatus(UserStatus.ACTIVE);
        shop = new Shop();
        shop.setId(UUID.randomUUID());
        shop.setStatus(ShopStatus.ACTIVE);
        product = new Product();
        product.setId(UUID.randomUUID());
        product.setShopId(shop.getId());
        product.setName("Kala shirt");
        product.setStatus(ProductStatus.ACTIVE);
        variant = new ProductVariant();
        ReflectionTestUtils.setField(variant, "id", UUID.randomUUID());
        variant.setProduct(product);
        variant.setStatus(ProductStatus.ACTIVE);
        variant.setPrice(new BigDecimal("125000.50"));
        cart = new Cart(user);
        cart.setId(UUID.randomUUID());
        subCart = new SubCart(cart, shop);
        subCart.setId(UUID.randomUUID());
        inventory = new Inventory();
        inventory.setVariant(variant);
        inventory.setQuantity(10);
        inventory.setReservedQuantity(3);
        request = new AddToCartRequest();
        request.setProductId(product.getId());
        request.setVariantId(variant.getId());
        request.setQuantity(2);
    }

    @Test
    void customerWithoutCartGetsEmptyResponseWithoutCreatingCart() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        var result = service.getCart(EMAIL);
        assertThat(result.getCartId()).isNull();
        assertThat(result.getShops()).isEmpty();
        assertThat(result.getTotalQuantity()).isZero();
        assertThat(result.getSubtotal()).isEqualByComparingTo("0.00");
        verify(carts, never()).save(any());
    }

    @Test
    void inactiveCustomerCannotReadCart() {
        user.setStatus(UserStatus.INACTIVE);
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        assertThatThrownBy(() -> service.getCart(EMAIL)).isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(carts, details);
    }

    @Test
    void unknownCustomerCannotReadCart() {
        assertThatThrownBy(() -> service.getCart(EMAIL)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(carts, details);
    }

    @Test
    void missingBodyOrProductOrVariantIsRejectedBeforeDatabaseAccess() {
        assertThatThrownBy(() -> service.addItem(EMAIL, null)).isInstanceOf(IllegalArgumentException.class);
        request.setProductId(null);
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        request.setProductId(product.getId());
        request.setVariantId(null);
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(users, carts, details, products, variants);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {0, -1})
    void rejectsInvalidQuantityBeforeAccessingCart(Integer quantity) {
        request.setQuantity(quantity);
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(users, carts, details);
    }

    @Test
    void rejectsVariantOfAnotherProduct() {
        loadProduct();
        Product other = new Product();
        other.setId(UUID.randomUUID());
        variant.setProduct(other);
        assertThatThrownBy(() -> service.addItem(EMAIL, request))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("does not belong");
        verifyNoInteractions(carts, subCarts, details, inventories);
    }

    @ParameterizedTest
    @EnumSource(value = ProductStatus.class, names = "ACTIVE", mode = EnumSource.Mode.EXCLUDE)
    void rejectsUnavailableProduct(ProductStatus status) {
        loadProduct();
        product.setStatus(status);
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(carts, subCarts, details, inventories);
    }

    @Test
    void rejectsInactiveVariant() {
        loadProduct();
        variant.setStatus(ProductStatus.INACTIVE);
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(carts, details, inventories);
    }

    @Test
    void rejectsVariantWithoutPrice() {
        loadProduct();
        variant.setPrice(null);
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(carts, details, inventories);
    }

    @Test
    void rejectsClosedShop() {
        loadProduct();
        shop.setStatus(ShopStatus.CLOSED);
        when(shops.findById(shop.getId())).thenReturn(Optional.of(shop));
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(carts, details, inventories);
    }

    @Test
    void addsNewLineAndReturnsCurrentServerPriceWithoutReservingStock() {
        prepareAdd();
        when(details.save(any(CartDetail.class))).thenAnswer(call -> {
            CartDetail saved = call.getArgument(0);
            saved.setId(UUID.randomUUID());
            return saved;
        });
        when(details.findDetailedByCartId(cart.getId())).thenReturn(List.of(line(2)));
        when(inventories.findByVariantIdIn(List.of(variant.getId()))).thenReturn(List.of(inventory));

        var result = service.addItem(EMAIL, request);

        assertThat(result.newItem()).isTrue();
        assertThat(result.cart().getTotalQuantity()).isEqualTo(2);
        assertThat(result.cart().getSubtotal()).isEqualByComparingTo("250001.00");
        var saved = ArgumentCaptor.forClass(CartDetail.class);
        verify(details).save(saved.capture());
        assertThat(saved.getValue().getVariant()).isSameAs(variant);
        assertThat(saved.getValue().getSubCart()).isSameAs(subCart);
        assertThat(saved.getValue().getQuantity()).isEqualTo(2);
        assertThat(inventory.getQuantity()).isEqualTo(10);
        assertThat(inventory.getReservedQuantity()).isEqualTo(3);
        verify(inventories, never()).save(any());
    }

    @Test
    void repeatedAddMergesQuantityInsteadOfCreatingDuplicateLine() {
        prepareAdd();
        CartDetail existing = line(3);
        when(details.findBySubCartIdAndVariantId(subCart.getId(), variant.getId())).thenReturn(Optional.of(existing));
        when(details.findDetailedByCartId(cart.getId())).thenReturn(List.of(existing));
        when(inventories.findByVariantIdIn(List.of(variant.getId()))).thenReturn(List.of(inventory));
        var result = service.addItem(EMAIL, request);
        assertThat(result.newItem()).isFalse();
        assertThat(existing.getQuantity()).isEqualTo(5);
        assertThat(result.cart().getTotalQuantity()).isEqualTo(5);
        assertThat(result.cart().getSubtotal()).isEqualByComparingTo("625002.50");
        verify(details, never()).save(any());
    }

    @Test
    void mergedQuantityCannotExceedUnreservedStock() {
        prepareAdd();
        CartDetail existing = line(6);
        when(details.findBySubCartIdAndVariantId(subCart.getId(), variant.getId())).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.addItem(EMAIL, request))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Available quantity: 7");
        assertThat(existing.getQuantity()).isEqualTo(6);
        verify(details, never()).save(any());
        verify(inventories, never()).save(any());
    }

    @Test
    void rejectsHugeQuantityWithoutOverflowOrWritingLine() {
        prepareAdd();
        request.setQuantity(Integer.MAX_VALUE);
        CartDetail existing = line(2);
        when(details.findBySubCartIdAndVariantId(subCart.getId(), variant.getId())).thenReturn(Optional.of(existing));
        assertThatThrownBy(() -> service.addItem(EMAIL, request)).isInstanceOf(IllegalArgumentException.class);
        assertThat(existing.getQuantity()).isEqualTo(2);
        verify(details, never()).save(any());
    }

    @Test
    void unavailableLineRemainsVisibleButIsExcludedFromCartAndShopTotals() {
        when(users.findByEmail(EMAIL)).thenReturn(Optional.of(user));
        when(carts.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(details.findDetailedByCartId(cart.getId())).thenReturn(List.of(line(8)));
        when(inventories.findByVariantIdIn(List.of(variant.getId()))).thenReturn(List.of(inventory));
        var result = service.getCart(EMAIL);
        var group = result.getShops().getFirst();
        assertThat(group.getItems()).hasSize(1);
        assertThat(group.getItems().getFirst().getAvailable()).isFalse();
        assertThat(group.getItems().getFirst().getAvailableStock()).isEqualTo(7);
        assertThat(group.getSubtotal()).isEqualByComparingTo("0.00");
        assertThat(group.getTotalQuantity()).isZero();
        assertThat(result.getSubtotal()).isEqualByComparingTo("0.00");
        assertThat(result.getTotalQuantity()).isZero();
    }

    @Test
    void updateAndRemoveRejectLineNotOwnedByCustomer() {
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        UUID detailId = UUID.randomUUID();
        UpdateCartItemRequest update = new UpdateCartItemRequest();
        update.setQuantity(1);
        assertThatThrownBy(() -> service.updateItemQuantity(EMAIL, detailId, update))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> service.removeItem(EMAIL, detailId)).isInstanceOf(ResourceNotFoundException.class);
        verify(details, times(2)).findOwnedById(detailId, user.getId());
        verify(details, never()).delete(any(CartDetail.class));
        verifyNoInteractions(inventories);
    }

    @Test
    void updateReplacesQuantityAndReturnsUpdatedTotal() {
        CartDetail existing = line(2);
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(details.findOwnedById(existing.getId(), user.getId())).thenReturn(Optional.of(existing));
        when(shops.findById(shop.getId())).thenReturn(Optional.of(shop));
        when(inventories.findFirstByVariantId(variant.getId())).thenReturn(Optional.of(inventory));
        when(details.findDetailedByCartId(cart.getId())).thenReturn(List.of(existing));
        when(inventories.findByVariantIdIn(List.of(variant.getId()))).thenReturn(List.of(inventory));
        UpdateCartItemRequest update = new UpdateCartItemRequest();
        update.setQuantity(4);
        var result = service.updateItemQuantity(EMAIL, existing.getId(), update);
        assertThat(existing.getQuantity()).isEqualTo(4);
        assertThat(result.getSubtotal()).isEqualByComparingTo("500002.00");
        verify(inventories, never()).save(any());
    }

    @Test
    void removingLastLineAlsoDeletesEmptyShopGroup() {
        CartDetail existing = line(2);
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(details.findOwnedById(existing.getId(), user.getId())).thenReturn(Optional.of(existing));
        var result = service.removeItem(EMAIL, existing.getId());
        verify(details).delete(existing);
        verify(subCarts).delete(subCart);
        assertThat(result.getShops()).isEmpty();
        assertThat(result.getCartId()).isEqualTo(cart.getId());
    }

    @Test
    void removingLinePreservesShopGroupWithOtherItems() {
        CartDetail existing = line(2);
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(details.findOwnedById(existing.getId(), user.getId())).thenReturn(Optional.of(existing));
        when(details.existsBySubCartId(subCart.getId())).thenReturn(true);
        service.removeItem(EMAIL, existing.getId());
        verify(details).delete(existing);
        verify(subCarts, never()).delete(any(SubCart.class));
    }

    private void loadProduct() {
        when(users.findByEmailForUpdate(EMAIL)).thenReturn(Optional.of(user));
        when(products.findById(product.getId())).thenReturn(Optional.of(product));
        when(variants.findById(variant.getId())).thenReturn(Optional.of(variant));
    }

    private void prepareAdd() {
        loadProduct();
        when(shops.findById(shop.getId())).thenReturn(Optional.of(shop));
        when(carts.findByUserId(user.getId())).thenReturn(Optional.of(cart));
        when(subCarts.findByCartIdAndShopId(cart.getId(), shop.getId())).thenReturn(Optional.of(subCart));
        when(inventories.findFirstByVariantId(variant.getId())).thenReturn(Optional.of(inventory));
    }

    private CartDetail line(int quantity) {
        CartDetail line = new CartDetail(subCart, variant, quantity);
        line.setId(UUID.randomUUID());
        return line;
    }
}
