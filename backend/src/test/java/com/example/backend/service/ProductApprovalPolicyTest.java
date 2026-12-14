package com.example.backend.service;

import com.example.backend.entity.Product;
import com.example.backend.entity.ProductStatus;
import com.example.backend.repository.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProductApprovalPolicyTest {
    @Mock ProductRepository products;
    @InjectMocks ProductApprovalPolicy policy;

    @ParameterizedTest
    @EnumSource(value = ProductStatus.class, names = {"ACTIVE", "INACTIVE"})
    void editingApprovedContentRequiresReviewAgain(ProductStatus status) {
        Product product = new Product();
        product.setStatus(status);
        assertThat(policy.markContentChanged(product)).isTrue();
        assertThat(product.getStatus()).isEqualTo(ProductStatus.PENDING);
        verify(products).save(product);
    }

    @ParameterizedTest
    @EnumSource(value = ProductStatus.class, names = {"ACTIVE", "INACTIVE"}, mode = EnumSource.Mode.EXCLUDE)
    void otherStatusesRemainUnchanged(ProductStatus status) {
        Product product = new Product();
        product.setStatus(status);
        assertThat(policy.markContentChanged(product)).isFalse();
        assertThat(product.getStatus()).isEqualTo(status);
        verifyNoInteractions(products);
    }

    @Test
    void missingProductDoesNotTriggerWrite() {
        assertThat(policy.markContentChanged(null)).isFalse();
        verifyNoInteractions(products);
    }
}
