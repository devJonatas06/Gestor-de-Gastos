package com.gastos.category;

import com.gastos.shared.EntryType;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("""
            SELECT c FROM Category c
            WHERE (:type IS NULL OR c.type = :type) AND (:includeArchived = true OR c.archived = false)
            """)
    List<Category> search(EntryType type, boolean includeArchived);

    @Query(value = "SELECT category_id FROM entry UNION SELECT category_id FROM series", nativeQuery = true)
    Set<Long> findIdsInUse();
}
