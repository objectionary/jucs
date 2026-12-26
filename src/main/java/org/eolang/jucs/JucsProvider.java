/*
 * SPDX-FileCopyrightText: Copyright (c) 2022-2026 Objectionary.com
 * SPDX-License-Identifier: MIT
 */
package org.eolang.jucs;

import java.io.IOException;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.jar.JarFile;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import org.cactoos.io.ResourceOf;
import org.cactoos.text.TextOf;
import org.cactoos.text.UncheckedText;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.support.AnnotationConsumer;
import org.junit.jupiter.params.support.ParameterDeclarations;

/**
 * Provider of the sources.
 *
 * @since 0.0.1
 */
final class JucsProvider implements ArgumentsProvider,
    AnnotationConsumer<ClasspathSource> {

    /**
     * Line separator used to split classpath listings.
     */
    private static final Pattern NEWLINE = Pattern.compile("\\R");

    /**
     * The annotation of the user.
     */
    private ClasspathSource annotation;

    @Override
    public void accept(final ClasspathSource ant) {
        this.annotation = ant;
    }

    @Override
    public Stream<? extends Arguments> provideArguments(
        final ParameterDeclarations params, final ExtensionContext ctx) {
        return this.yamls(
            "",
            params.get(1)
                .map(param -> String.class.equals(param.getParameterType()))
                .orElse(false)
        ).stream();
    }

    private Collection<Arguments> yamls(final String prefix, final boolean withpath) {
        final Collection<Arguments> out = new ArrayList<>(0);
        final String home = String.format("%s/%s", this.sanitized(), prefix);
        final PathMatcher matcher = FileSystems.getDefault().getPathMatcher(
            String.format("glob:%s", this.annotation.glob())
        );
        for (final String sub : JucsProvider.listing(home)) {
            if (sub.isEmpty()) {
                continue;
            }
            final Path path = Paths.get(String.format("%s%s", prefix, sub));
            if (JucsProvider.directory(String.format("%s%s", home, sub))) {
                out.addAll(this.yamls(String.format("%s%s/", prefix, sub), withpath));
            } else if (matcher.matches(path)) {
                final String content = new UncheckedText(
                    new TextOf(new ResourceOf(String.format("%s%s", home, sub)))
                ).asString();
                final String normalized = JucsProvider.normalize(path);
                if (withpath) {
                    out.add(
                        Arguments.of(Named.of(normalized, content), normalized)
                    );
                } else {
                    out.add(Arguments.of(Named.of(normalized, content)));
                }
            }
        }
        return out;
    }

    private static Collection<String> listing(final String home) {
        final URL url = Thread.currentThread().getContextClassLoader().getResource(home);
        final Collection<String> subs;
        if (JucsProvider.packed(url)) {
            subs = JucsProvider.entries(url);
        } else {
            subs = Arrays.asList(
                JucsProvider.NEWLINE.split(
                    new UncheckedText(new TextOf(new ResourceOf(home))).asString(), -1
                )
            );
        }
        return subs;
    }

    private static Collection<String> entries(final URL url) {
        final JarURLConnection conn = JucsProvider.connection(url);
        final String base = conn.getEntryName();
        final Collection<String> subs = new LinkedHashSet<>(0);
        try (JarFile jar = conn.getJarFile()) {
            jar.stream()
                .map(ZipEntry::getName)
                .filter(name -> name.length() > base.length() && name.startsWith(base))
                .map(name -> name.substring(base.length()).split("/", 2)[0])
                .forEach(subs::add);
        } catch (final IOException ex) {
            throw new IllegalStateException(ex);
        }
        return subs;
    }

    private static boolean directory(final String name) {
        final URL url = Thread.currentThread().getContextClassLoader().getResource(name);
        boolean dir = false;
        if (Objects.nonNull(url) && "file".equals(url.getProtocol())) {
            try {
                dir = Files.isDirectory(Paths.get(url.toURI()));
            } catch (final URISyntaxException ex) {
                throw new IllegalStateException(ex);
            }
        } else if (JucsProvider.packed(url)) {
            final JarURLConnection conn = JucsProvider.connection(url);
            try (JarFile jar = conn.getJarFile()) {
                final ZipEntry entry = jar.getEntry(conn.getEntryName());
                dir = Objects.nonNull(entry) && entry.isDirectory();
            } catch (final IOException ex) {
                throw new IllegalStateException(ex);
            }
        }
        return dir;
    }

    private static boolean packed(final URL url) {
        return Objects.nonNull(url) && "jar".equals(url.getProtocol());
    }

    private static JarURLConnection connection(final URL url) {
        try {
            final JarURLConnection conn = (JarURLConnection) url.openConnection();
            conn.setUseCaches(false);
            return conn;
        } catch (final IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String normalize(final Path path) {
        return path.toString().replace('\\', '/');
    }

    private String sanitized() {
        final String path = this.annotation.value();
        int begin = 0;
        int end = path.length();
        while (begin < end && path.charAt(begin) == '/') {
            begin += 1;
        }
        while (end > begin && path.charAt(end - 1) == '/') {
            end -= 1;
        }
        if (begin == end) {
            throw new IllegalArgumentException(
                String.format("@ClasspathSource must name a classpath directory, got \"%s\"", path)
            );
        }
        return path.substring(begin, end);
    }
}
