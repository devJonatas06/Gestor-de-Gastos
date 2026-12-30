package com.gastos.entry;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface EntryRepository extends JpaRepository<Entry, Long> {


    @Query("""
            SELECT e FROM Entry e JOIN FETCH e.category c
            WHERE e.date >= :from AND e.date < :to
              AND (:categoryId IS NULL OR c.id = :categoryId)
            ORDER BY e.date DESC, e.id DESC
            """)
    List<Entry> findInRange(LocalDate from, LocalDate to, Long categoryId);

    default List<Entry> findByMonth(YearMonth month, Long categoryId) {
        return findInRange(month.atDay(1), month.plusMonths(1).atDay(1), categoryId);
    }
}
