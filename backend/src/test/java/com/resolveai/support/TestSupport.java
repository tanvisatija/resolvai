package com.resolveai.support;

import org.testcontainers.DockerClientFactory;

public final class TestSupport {

    private TestSupport() {
    }

    public static boolean isDockerAvailable() {
        try {
            return DockerClientFactory.instance().isDockerAvailable();
        } catch (Exception ex) {
            return false;
        }
    }
}
