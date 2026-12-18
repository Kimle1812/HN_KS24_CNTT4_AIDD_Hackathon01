package com.tutorhub.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ExtensionHistorySchema implements HibernatePropertiesCustomizer {
  private final JdbcTemplate jdbc;

  public ExtensionHistorySchema(DataSource dataSource) {
    this.jdbc = new JdbcTemplate(dataSource);
  }

  @Override
  public void customize(Map<String, Object> hibernateProperties) {
    if (!"update".equals(hibernateProperties.get("hibernate.hbm2ddl.auto"))) {
      return;
    }

    // Run before Hibernate's schema update so existing history dates are preserved.
    List<String> legacyColumns = jdbc.queryForList("""
        select column_name from information_schema.columns
        where table_schema = database() and table_name = 'session_extensions'
          and (column_name = 'created_date' or (column_name = 'hourly_rate' and is_nullable = 'NO'))
        """, String.class);
    List<String> changes = new ArrayList<>();
    if (legacyColumns.contains("created_date")) {
      changes.add("rename column created_date to extended_date");
    }
    if (legacyColumns.contains("hourly_rate")) {
      changes.add("modify column hourly_rate int null");
    }
    if (!changes.isEmpty()) {
      jdbc.execute("alter table session_extensions " + String.join(", ", changes));
    }
  }
}
