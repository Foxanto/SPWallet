package ru.foxanto.spwallet.connect;

import java.util.List;

/** Модели ответов API сайта SPConnect (поля совпадают с JSON). */
public final class ConnectDto {
    private ConnectDto() {}

    public record ServerInfo(String id, String name, List<String> hosts) {}

    public record ModConfigResponse(int protocol, List<ServerInfo> servers) {}

    public record AuthChallenge(String serverId) {}

    public record AuthResult(String token, String uuid, String name, long expiresIn) {}

    public record OrgInfo(String id, String name, String description, String color, String icon, int cooldownMinutes, int cooldownRemaining) {}

    public record OrgRef(String id, String name, String color, String icon) {
        public OrgRef(String id, String name, String color) {
            this(id, name, color, null);
        }
    }

    public record Player(String uuid, String name) {}

    public record CallInfo(
            String id,
            OrgRef org,
            Player caller,
            String server,
            String dimension,
            int x,
            int y,
            int z,
            String message,
            String status,
            String acceptedBy,
            String acceptedByUuid,
            CallZone zone
    ) {
        /** Без места встречи — для тех, кто собирает вызов сам (тесты, отладка). */
        public CallInfo(String id, OrgRef org, Player caller, String server, String dimension, int x, int y, int z,
                        String message, String status, String acceptedBy, String acceptedByUuid) {
            this(id, org, caller, server, dimension, x, y, z, message, status, acceptedBy, acceptedByUuid, null);
        }
    }

    /** Место встречи вызова: зона SPTour с её значком и центром. */
    public record CallZone(Integer id, String name, String icon, Integer x, Integer y, Integer z) {}

    /** Прямоугольник зоны по X и Z. */
    public record Area(int x1, int z1, int x2, int z2) {
        public boolean contains(double x, double z) {
            return x >= this.x1 && x <= this.x2 + 1 && z >= this.z1 && z <= this.z2 + 1;
        }
    }

    /** Зона SPTour — место, которое можно выбрать местом встречи. */
    public record Zone(int id, String name, String description, String dimension, int x, int y, int z, String color,
                       Area area, String icon) {}

    public record CreateCallResult(CallInfo call, int employeesOnline) {}

    public record CreateCallRequest(String orgId, String server, String dimension, int x, int y, int z, String message,
                                    Integer zoneId) {}

    public record Me(String uuid, String name, List<OrgRef> employeeOf) {}

    /** Сообщение реалтайм-канала: type = hello | call.new | call.updated | review.new | pong */
    public record Event(String type, CallInfo call, ReviewInfo review) {}

    /** Оценка игрока: у своего вызова — его собственная. */
    public record MyReview(int rating, String text) {}

    /** Свой вызов игрока за последние сутки. */
    public record MyCall(
            String id,
            OrgRef org,
            String status,
            String acceptedBy,
            String createdAt,
            MyReview review
    ) {}

    /** Отзыв о сотруднике. */
    public record ReviewInfo(String id, OrgRef org, String callerName, int rating, String text, String createdAt) {}

    public record Summary(Double average, int count) {}

    public record OrgSummary(OrgRef org, Double average, int count) {}

    /** Отзывы о самом игроке как о сотруднике. */
    public record ReviewsAbout(Summary total, List<OrgSummary> orgs, List<ReviewInfo> reviews) {}
}
