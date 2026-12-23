package com.thirdmoira.offer_backend.data;

import com.thirdmoira.offer_backend.data.entities.ServiceCategoryEntity;
import com.thirdmoira.offer_backend.data.exceptions.ServiceCategoryInUseException;
import com.thirdmoira.offer_backend.data.jpa.ServiceCategoryJpaRepository;
import com.thirdmoira.offer_backend.data.mappers.EntityDomainServiceCategoryMapper;
import com.thirdmoira.offer_backend.domain.models.ServiceCategory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.dao.DataIntegrityViolationException;
import org.hibernate.exception.ConstraintViolationException;
import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

@Component
public class ServiceCategoryRepository {
    @Autowired
    private ServiceCategoryJpaRepository jpaRepository;
    @Autowired
    private EntityDomainServiceCategoryMapper entityDomainServiceCategoryMapper;

    public List<ServiceCategory> getByUserId(Long userId) {
        return jpaRepository.findAllByUserUserId(userId)
                .stream()
                .map(entityDomainServiceCategoryMapper::toDomain)
                .toList();
    }

    public Optional<ServiceCategoryEntity> findEntityByIdAndUserId(Long id, Long userId) {
        return jpaRepository.findByIdAndUserUserId(id, userId);
    }

    public ServiceCategory toDomain(ServiceCategoryEntity entity) {
        return entityDomainServiceCategoryMapper.toDomain(entity);
    }

    public ServiceCategory create(Long userId, String name) {
        return save(entityDomainServiceCategoryMapper.toEntity(null, userId, name));
    }

    public ServiceCategory save(ServiceCategoryEntity entity) {
        return toDomain(jpaRepository.save(entity));
    }

    public void deleteAndFlush(ServiceCategoryEntity entity) {
        try {
            jpaRepository.delete(entity);
            jpaRepository.flush();
        } catch (DataIntegrityViolationException ex) {
            boolean matchingConstraint = false;
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof ConstraintViolationException violation
                        && "23503".equals(violation.getSQLState())
                        && "fk_service_category".equalsIgnoreCase(violation.getConstraintName())) {
                    matchingConstraint = true;
                }
                if (cause instanceof SQLException sqlException) {
                    Boolean postgresMatch = isCategoryForeignKeyViolation(sqlException);
                    if (postgresMatch != null) {
                        if (postgresMatch) {
                            throw new ServiceCategoryInUseException("Service category is in use", ex);
                        }
                        throw ex;
                    }
                }
            }
            if (matchingConstraint) {
                throw new ServiceCategoryInUseException("Service category is in use", ex);
            }
            throw ex;
        }
    }

    private Boolean isCategoryForeignKeyViolation(SQLException exception) {
        for (SQLException current = exception; current != null; current = current.getNextException()) {
            if (current instanceof PSQLException postgres) {
                ServerErrorMessage error = postgres.getServerErrorMessage();
                if (error != null) {
                    return "23503".equals(postgres.getSQLState())
                            && "fk_service_category".equals(error.getConstraint())
                            && (error.getTable() == null || "services".equals(error.getTable()));
                }
            }
        }
        return null;
    }
}
