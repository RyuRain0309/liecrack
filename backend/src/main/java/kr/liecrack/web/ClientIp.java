package kr.liecrack.web;

import jakarta.servlet.http.HttpServletRequest;

/**
 * 요청한 사람의 IP. 배포에서는 CloudFront가 X-Forwarded-For 맨 끝에 접속한 IP를 붙여 보낸다.
 * 앞쪽 값은 접속한 쪽이 마음대로 적을 수 있으므로 맨 끝 값만 쓴다. 헤더가 없으면(직접 접속, 테스트) 소켓 주소.
 */
final class ClientIp {

    private ClientIp() {
    }

    static String of(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] parts = forwarded.split(",");
            String last = parts[parts.length - 1].strip();
            if (!last.isEmpty()) {
                return last;
            }
        }
        return request.getRemoteAddr();
    }
}
