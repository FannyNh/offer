package com.thirdmoira.offer_backend.data;

import com.thirdmoira.offer_backend.data.jpa.UnitJpaRepository;
import com.thirdmoira.offer_backend.data.mappers.EntityDomainUnitMapper;
import com.thirdmoira.offer_backend.domain.models.Unit;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class UnitRepository {
    private final UnitJpaRepository jpaRepository;
    private final EntityDomainUnitMapper mapper;
    private final JdbcTemplate jdbcTemplate;
    private final boolean postgres;
    private final Object unitCreationLock = new Object();

    public UnitRepository(UnitJpaRepository jpaRepository, EntityDomainUnitMapper mapper, JdbcTemplate jdbcTemplate) {
        this.jpaRepository = jpaRepository;
        this.mapper = mapper;
        this.jdbcTemplate = jdbcTemplate;
        this.postgres = Boolean.TRUE.equals(jdbcTemplate.execute(
                (ConnectionCallback<Boolean>) connection ->
                        "PostgreSQL".equalsIgnoreCase(connection.getMetaData().getDatabaseProductName())));
    }

    public List<Unit> getAll() {
        return jpaRepository.findAll().stream().map(mapper::toDomain).toList();
    }

    public Optional<Unit> findById(Long id) {
        return jpaRepository.findById(id).map(mapper::toDomain);
    }

    public Optional<Unit> findByCode(String code) {
        return jpaRepository.findByCode(code).map(mapper::toDomain);
    }

    public Unit create(String code, String label) {
        return mapper.toDomain(jpaRepository.save(mapper.toEntity(null, code, label)));
    }

    @Transactional
    public Unit createOrGetByCode(String code, String label) {
        if (postgres) {
            return createOrGetByCodePostgres(code, label);
        }
        synchronized (unitCreationLock) {
            return findByCode(code).orElseGet(() -> create(code, label));
        }
    }

    private Unit createOrGetByCodePostgres(String code, String label) {
        String insertSql = """
                INSERT INTO units (code, label)
                VALUES (?, ?)
                ON CONFLICT (code) DO NOTHING
                RETURNING id, code, label
                """;
        Optional<Unit> inserted = jdbcTemplate.query(insertSql, (resultSet, rowNum) -> mapUnit(resultSet), code, label)
                .stream()
                .findFirst();
        if (inserted.isPresent()) {
            return inserted.get();
        }

        String selectSql = "SELECT id, code, label FROM units WHERE code = ?";
        return jdbcTemplate.query(selectSql, (resultSet, rowNum) -> mapUnit(resultSet), code).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Unit lookup failed after insert"));
    }

    private Unit mapUnit(java.sql.ResultSet resultSet) throws java.sql.SQLException {
        Unit unit = new Unit();
        unit.setId(resultSet.getLong("id"));
        unit.setCode(resultSet.getString("code"));
        unit.setLabel(resultSet.getString("label"));
        return unit;
    }
}
