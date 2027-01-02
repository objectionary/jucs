/*
 * SPDX-FileCopyrightText: Copyright (c) 2022-2026 Objectionary.com
 * SPDX-License-Identifier: MIT
 */
package org.eolang.jucs;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;

/**
 * Tests for fixtures packaged in a JAR.
 *
 * @since 1.0
 */
@ExtendWith(JucsProviderJarTest.PackedFixtures.class)
final class JucsProviderJarTest {

    @ParameterizedTest
    @ClasspathSource(value = "packaged", glob = "**.txt")
    void readsFixtureFromJar(final String content, final String path) {
        Assertions.assertIterableEquals(
            Arrays.asList("hello", "nested/case.txt"),
            Arrays.asList(content, path),
            "A fixture packaged in a JAR must be found with its relative path"
        );
    }

    @ParameterizedTest
    @ClasspathSource("packaged/nested")
    void readsDirectChildFromJarByDefault(final String content, final String path) {
        Assertions.assertIterableEquals(
            Arrays.asList("hello", "case.txt"),
            Arrays.asList(content, path),
            "The default glob must match a direct child relative to the selected JAR directory"
        );
    }

    /**
     * Puts a JAR with fixtures on the context class loader.
     *
     * @since 1.0
     */
    static final class PackedFixtures implements BeforeAllCallback, AfterAllCallback {

        @Override
        @SuppressWarnings("PMD.CloseResource")
        public void beforeAll(final ExtensionContext ctx) throws IOException {
            final Path jar = Files.createTempFile("fixtures", ".jar");
            try (
                OutputStream file = Files.newOutputStream(jar);
                JarOutputStream out = new JarOutputStream(file)
            ) {
                out.putNextEntry(new JarEntry("packaged/"));
                out.closeEntry();
                out.putNextEntry(new JarEntry("packaged/nested/"));
                out.closeEntry();
                out.putNextEntry(new JarEntry("packaged/nested/case.txt"));
                out.write("hello".getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
            final Thread thread = Thread.currentThread();
            final ExtensionContext.Store store = PackedFixtures.store(ctx);
            store.put(Path.class, jar);
            final URLClassLoader loader = new URLClassLoader(
                new URL[] {jar.toUri().toURL()}, thread.getContextClassLoader()
            );
            store.put(URLClassLoader.class, loader);
            thread.setContextClassLoader(loader);
        }

        @Override
        public void afterAll(final ExtensionContext ctx) throws IOException {
            final ExtensionContext.Store store = PackedFixtures.store(ctx);
            try (URLClassLoader loader = store.get(URLClassLoader.class, URLClassLoader.class)) {
                Thread.currentThread().setContextClassLoader(loader.getParent());
            }
            Files.delete(store.get(Path.class, Path.class));
        }

        private static ExtensionContext.Store store(final ExtensionContext ctx) {
            return ctx.getStore(ExtensionContext.Namespace.create(PackedFixtures.class));
        }
    }
}
