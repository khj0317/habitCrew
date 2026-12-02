package com.habitcrew.global.web;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 요청을 보낸 사람의 IP (체험 계정 생성 제한, 로그인 전 요청 수 제한에 쓴다).
 *
 * <p>배포 환경에서는 브라우저 → Vercel → Render → 서버 순서로 프록시를 거치므로 getRemoteAddr()는 프록시 주소다.
 * 프록시는 X-Forwarded-For 끝에 자기가 받은 상대의 IP를 붙이므로, 믿을 수 있는 프록시 수(trusted-proxy-hops)만큼
 * 오른쪽에서 센 값이 실제 사용자 IP다. 맨 왼쪽 값은 사용자가 마음대로 넣을 수 있어서 쓰지 않는다.
 * 프록시가 없는 로컬은 0 (getRemoteAddr 그대로).
 */
@Component
public class ClientIp {

    private final int trustedProxyHops;

    public ClientIp(@Value("${habitcrew.trusted-proxy-hops:0}") int trustedProxyHops) {
        this.trustedProxyHops = trustedProxyHops;
    }

    public String of(HttpServletRequest request) {
        return resolve(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustedProxyHops);
    }

    static String resolve(String remoteAddr, String forwardedFor, int trustedProxyHops) {
        if (trustedProxyHops <= 0 || forwardedFor == null || forwardedFor.isBlank()) {
            return remoteAddr;
        }
        String[] hops = forwardedFor.split(",");
        // 오른쪽에서 trustedProxyHops번째. 목록이 그보다 짧으면 가장 왼쪽 (프록시를 덜 거쳐 온 요청)
        String ip = hops[Math.max(0, hops.length - trustedProxyHops)].strip();
        return ip.isEmpty() || ip.length() > 45 ? remoteAddr : ip;
    }
}
