package com.ssafy.resolve.domain.admin.dto;

/**
 * 시스템 상태 한 줄. name: SERVER / DATABASE / AI_SERVER, status: UP / DOWN.
 * message 는 DOWN 일 때 예외 종류 · 상태만 (연결 정보 · 비밀값은 담지 않는다)
 */
public record AdminHealthComponent(String name, String status, Long latencyMs, String version, String message) {

    public static AdminHealthComponent up(String name, Long latencyMs, String version) {
        return new AdminHealthComponent(name, "UP", latencyMs, version, null);
    }

    public static AdminHealthComponent down(String name, Long latencyMs, String message) {
        return new AdminHealthComponent(name, "DOWN", latencyMs, null, message);
    }
}
