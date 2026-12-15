package app.config;

import java.io.IOException;
import java.nio.file.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.sqlite.SQLiteDataSource;

@Configuration
public class DatabaseConfig {
    @Bean
    public SQLiteDataSource dataSource(@Value("${validator.database}") String file) throws IOException {
        Path path = Paths.get(file).toAbsolutePath().normalize();
        Files.createDirectories(path.getParent());
        SQLiteDataSource source = new SQLiteDataSource();
        source.setUrl("jdbc:sqlite:" + path);
        source.setEnforceForeignKeys(true);
        source.setBusyTimeout(5000);
        return source;
    }
}
