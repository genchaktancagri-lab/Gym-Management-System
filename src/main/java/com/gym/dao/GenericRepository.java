package com.gym.dao;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Veritabanı erişim katmanı için genel CRUD arayüzü (Interface).
 */
public interface GenericRepository<T> {

    List<T> findAll() throws SQLException;

    Optional<T> findById(Long id) throws SQLException;

    T save(T entity) throws SQLException;

    T update(T entity) throws SQLException;

    boolean deleteById(Long id) throws SQLException;
}
