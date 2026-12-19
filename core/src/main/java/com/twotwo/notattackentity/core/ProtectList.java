package com.twotwo.notattackentity.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 보호 목록. 마인크래프트 코드를 전혀 쓰지 않으므로 모든 버전·로더가 이 파일을 그대로 공유한다.
 * 엔티티는 문자열 두 개로만 다룬다: UUID("a1b2-...")와 종류 ID("minecraft:villager").
 * core는 1.12.2(Java 8)도 공유하므로 Java 8 문법만 쓴다.
 *
 * 싱글플레이·내가 연 LAN에선 내장 서버가 같은 목록을 읽어 피해 자체를 무효로 한다.
 * 클라이언트 스레드(전환)와 서버 스레드(피해 판정)가 동시에 쓰므로 동시 접근에 안전한 Set을 쓴다.
 */
public final class ProtectList {
    public enum State { NONE, ENTITY, TYPE }

    private static final String FILE_NAME = "notattackentity.txt";
    private static final Set<String> types = ConcurrentHashMap.newKeySet();
    private static final Set<String> entities = ConcurrentHashMap.newKeySet();
    private static Path file;
    /** 이 컴퓨터에서 플레이 중인 플레이어의 UUID. 내장 서버는 이 사람의 공격만 막는다(LAN 손님은 안 막음). */
    private static volatile String owner;

    private ProtectList() {}

    public static void load(Path configDir) {
        file = configDir.resolve(FILE_NAME);
        types.clear();
        entities.clear();
        if (!Files.exists(file)) return;
        try {
            for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
                line = line.trim();
                if (line.startsWith("type ")) types.add(line.substring(5).trim());
                else if (line.startsWith("entity ")) entities.add(line.substring(7).trim());
            }
        } catch (IOException e) {
            System.err.println("[NotAttackEntity] " + FILE_NAME + " 읽기 실패: " + e);
        }
    }

    public static boolean isProtected(String uuid, String typeId) {
        return types.contains(typeId) || entities.contains(uuid);
    }

    /** 클라이언트가 매 틱 알려 준다. */
    public static void setOwner(String playerUuid) {
        owner = playerUuid;
    }

    /** 내장 서버의 피해 판정용: 공격한 사람이 이 컴퓨터의 플레이어이고 대상이 보호 중이면 true. 자기 자신은 제외. */
    public static boolean blocksDamage(String attackerUuid, String targetUuid, String targetType) {
        String me = owner;
        return me != null && me.equals(attackerUuid) && !attackerUuid.equals(targetUuid)
                && isProtected(targetUuid, targetType);
    }

    public static State stateOf(String uuid, String typeId) {
        if (types.contains(typeId)) return State.TYPE;
        if (entities.contains(uuid)) return State.ENTITY;
        return State.NONE;
    }

    /** 보호 없음 → 이 개체만 → 이 종류 전부 → 보호 없음 순으로 넘기고, 바뀐 상태를 돌려준다. */
    public static State cycle(String uuid, String typeId) {
        State next;
        State now = stateOf(uuid, typeId);
        if (now == State.NONE) {
            entities.add(uuid);
            next = State.ENTITY;
        } else if (now == State.ENTITY) {
            entities.remove(uuid);
            types.add(typeId);
            next = State.TYPE;
        } else {
            types.remove(typeId);
            entities.remove(uuid);
            next = State.NONE;
        }
        save();
        return next;
    }

    private static synchronized void save() {
        if (file == null) return;
        List<String> lines = new ArrayList<>();
        lines.add("# Not Attack Entity 보호 목록. type = 종류 전체, entity = 개체 하나(UUID)");
        for (String t : types) lines.add("type " + t);
        for (String u : entities) lines.add("entity " + u);
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            System.err.println("[NotAttackEntity] " + FILE_NAME + " 저장 실패: " + e);
        }
    }
}
