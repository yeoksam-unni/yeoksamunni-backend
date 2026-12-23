package com.yeoksamunni.gmskey;

import com.yeoksamunni.common.exception.ApiException;
import com.yeoksamunni.common.interceptor.LoginInterceptor;
import com.yeoksamunni.member.dto.MemberResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

// 내 GMS 키 (로그인 필요). 넣어 두면 크레딧 대신 이 키로 AI를 부름
@RestController
@RequestMapping("/api/members/me/gms-key")
public class GmsKeyController {

    private final GmsKeyStore store;
    private final GmsKeyChecker checker;
    private final boolean enabled;

    public GmsKeyController(GmsKeyStore store, GmsKeyChecker checker,
                            @Value("${yeoksam.gms.own-key-enabled}") boolean enabled) {
        this.store = store;
        this.checker = checker;
        this.enabled = enabled;
    }

    @GetMapping
    public GmsKeyResponse get(HttpSession session) {
        return GmsKeyResponse.of(enabled, store.find(session));
    }

    @PutMapping
    public GmsKeyResponse save(
            @SessionAttribute(name = LoginInterceptor.LOGIN_MEMBER) MemberResponse loginMember,
            @RequestBody GmsKeyRequest request, HttpSession session) {
        if (!enabled) {
            throw new ApiException(HttpStatus.FORBIDDEN, "OWN_KEY_DISABLED", "내 GMS 키는 아직 쓸 수 없어요");
        }
        String key = checker.check(request.key());
        store.save(session, loginMember.getId(), key);
        return GmsKeyResponse.of(true, key);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(HttpSession session) {
        store.remove(session);
    }
}
