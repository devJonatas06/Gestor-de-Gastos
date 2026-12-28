package com.gastos.config;

import java.sql.Types;
import java.util.Set;
import org.hibernate.community.dialect.SQLiteDialect;

/**
 * No SQLite todo inteiro é INTEGER de até 64 bits, inclusive long e boolean. Sem esta equivalência,
 * {@code ddl-auto=validate} recusa o schema porque espera "bigint" e "boolean".
 */
public class StrictSqliteDialect extends SQLiteDialect {

    private static final Set<Integer> STORED_AS_INTEGER = Set.of(Types.INTEGER, Types.BIGINT, Types.BOOLEAN,
            Types.BIT, Types.TINYINT, Types.SMALLINT);

    @Override
    public boolean equivalentTypes(int typeCode1, int typeCode2) {
        return STORED_AS_INTEGER.contains(typeCode1) && STORED_AS_INTEGER.contains(typeCode2)
                || super.equivalentTypes(typeCode1, typeCode2);
    }
}
