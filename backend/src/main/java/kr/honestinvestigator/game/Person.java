package kr.honestinvestigator.game;

/**
 * 말을 걸 수 있는 인물: 용의자 또는 동료 수사관.
 *
 * @param title     용의자는 공개 프로필, 수사관은 직책
 * @param retort    헛짚었을 때 대사(용의자만)
 * @param specialty 감정 분야(수사관만)
 */
public record Person(
        String npcId,
        String name,
        String title,
        String description,
        String roomId,
        boolean suspect,
        String persona,
        String deflect,
        String retort,
        String specialty) {
}
