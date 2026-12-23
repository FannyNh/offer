package com.thirdmoira.offer_backend.data;

import com.thirdmoira.offer_backend.data.entities.ServiceCategoryEntity;
import com.thirdmoira.offer_backend.data.exceptions.ServiceCategoryInUseException;
import com.thirdmoira.offer_backend.data.jpa.ServiceCategoryJpaRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ServiceCategoryRepositoryTest {
    @InjectMocks
    private ServiceCategoryRepository repository;
    @Mock
    private ServiceCategoryJpaRepository jpa;

    @Test
    void translatesCategoryForeignKeyViolationAtFlush() {
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        DataIntegrityViolationException failure = violation("23503", "fk_service_category");
        doThrow(failure).when(jpa).flush();

        ServiceCategoryInUseException result = assertThrows(ServiceCategoryInUseException.class,
                () -> repository.deleteAndFlush(entity));
        assertSame(failure, result.getCause());
        verify(jpa).delete(entity);
    }

    @Test
    void preservesUnrelatedIntegrityErrors() {
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        for (DataIntegrityViolationException failure : new DataIntegrityViolationException[]{
                violation("23503", "some_other_fk"),
                violation("23505", "fk_service_category"),
                new DataIntegrityViolationException("unknown")
        }) {
            doThrow(failure).when(jpa).flush();
            assertSame(failure, assertThrows(DataIntegrityViolationException.class,
                    () -> repository.deleteAndFlush(entity)));
        }
    }

    @Test
    void translatesStructuredPostgresErrorEvenWhenMessageIsLocalized() {
        ServiceCategoryEntity entity = new ServiceCategoryEntity();
        PSQLException sql = new PSQLException(new ServerErrorMessage(
                "SERROR\0C23503\0Mlocalized error\0tservices\0nfk_service_category\0\0"));
        SQLException batch = new SQLException("batch failed");
        batch.setNextException(sql);
        doThrow(new DataIntegrityViolationException("flush failed", batch)).when(jpa).flush();
        assertThrows(ServiceCategoryInUseException.class, () -> repository.deleteAndFlush(entity));
    }

    @Test
    void doesNotTranslatePostgresErrorForDifferentTable() {
        PSQLException sql = new PSQLException(new ServerErrorMessage(
                "SERROR\0C23503\0Mlocalized error\0tother_table\0nfk_service_category\0\0"));
        DataIntegrityViolationException failure = new DataIntegrityViolationException("flush failed",
                new ConstraintViolationException("foreign key", sql, "fk_service_category"));
        doThrow(failure).when(jpa).flush();
        assertSame(failure, assertThrows(DataIntegrityViolationException.class,
                () -> repository.deleteAndFlush(new ServiceCategoryEntity())));
    }

    private DataIntegrityViolationException violation(String sqlState, String constraint) {
        return new DataIntegrityViolationException("flush failed",
                new ConstraintViolationException("foreign key", new SQLException("failure", sqlState), constraint));
    }
}
