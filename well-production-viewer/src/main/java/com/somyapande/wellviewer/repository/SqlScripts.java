package com.somyapande.wellviewer.repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Loads a classpath SQL script and runs each statement.
 * <p>
 * The splitter drops {@code --} line comments, then splits on {@code ;}.
 * That is enough for {@code V1__create_schema.sql}, which has no string
 * literals containing semicolons.
 */
final class SqlScripts {

    private SqlScripts() {
    }

    static String readClasspath(String resourcePath) {
        try (InputStream in = SqlScripts.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new DataAccessException("Classpath resource not found: " + resourcePath);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DataAccessException("Failed to read " + resourcePath, e);
        }
    }

    static List<String> splitStatements(String script) {
        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\n", -1)) {
            String trimmed = line.trim();
            if (trimmed.startsWith("--") || trimmed.isEmpty()) {
                continue;
            }
            withoutComments.append(line).append('\n');
        }
        List<String> statements = new ArrayList<>();
        for (String part : withoutComments.toString().split(";")) {
            String sql = part.trim();
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
        }
        return statements;
    }

    static void executeClasspath(Connection connection, String resourcePath) {
        String script = readClasspath(resourcePath);
        try (Statement statement = connection.createStatement()) {
            for (String sql : splitStatements(script)) {
                statement.execute(sql);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to apply " + resourcePath, e);
        }
    }
}
