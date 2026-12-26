/*
 * SPDX-FileCopyrightText: Copyright (c) 2022-2026 Objectionary.com
 * SPDX-License-Identifier: MIT
 */
package org.eolang.jucs;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.support.ParameterDeclarations;
import org.mockito.Mockito;

/**
 * Tests for directory values supplied to the provider.
 *
 * @since 1.0
 */
final class JucsProviderDirectoryTest {

    @Test
    @ClasspathSource("")
    void rejectsEmptyDirectory(final TestInfo info) {
        Assertions.assertTrue(
            JucsProviderDirectoryTest.rejection(info).contains("@ClasspathSource"),
            "The error must identify the annotation that needs a directory"
        );
    }

    @Test
    @ClasspathSource("/")
    void rejectsSlash(final TestInfo info) {
        Assertions.assertTrue(
            JucsProviderDirectoryTest.rejection(info).contains("\"/\""),
            "The error must show the rejected directory"
        );
    }

    @Test
    @ClasspathSource("///")
    void rejectsSeveralSlashes(final TestInfo info) {
        Assertions.assertTrue(
            JucsProviderDirectoryTest.rejection(info).contains("\"///\""),
            "A slash-only path must be diagnosed with its original spelling"
        );
    }

    @ParameterizedTest
    @ClasspathSource(value = "//sample//", glob = "*.txt")
    void trimsOuterSlashes(final String content, final String path) {
        Assertions.assertEquals(
            "case.txt", path, "Repeated boundary slashes must leave the same relative path"
        );
    }

    private static String rejection(final TestInfo info) {
        final JucsProvider provider = new JucsProvider();
        provider.accept(
            info.getTestMethod().orElseThrow(IllegalStateException::new)
                .getAnnotation(ClasspathSource.class)
        );
        return Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> provider.provideArguments(
                Mockito.mock(ParameterDeclarations.class), Mockito.mock(ExtensionContext.class)
            ),
            "JUnit must receive a directory error when requesting arguments"
        ).getMessage();
    }
}
