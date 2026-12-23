package com.yeoksamunni.guest;

import com.yeoksamunni.credit.CreditService;
import com.yeoksamunni.member.dto.Member;
import com.yeoksamunni.member.dto.MemberResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class GuestService {

    private final GuestDao guestDao;
    private final GuestIpLimiter ipLimiter;
    private final CreditService creditService;

    @Transactional
    public MemberResponse create(String ip) {
        ipLimiter.take(ip);
        Member guest = new Member();
        guest.setNickname("게스트");
        guest.setGuest(true);
        guestDao.insertGuest(guest);
        creditService.grantGuest(guest.getId());
        return MemberResponse.from(guest);
    }

    // 지난 게스트 정리. 리포트와 일정도 같이 지워짐
    @Scheduled(cron = "0 10 * * * *")
    public void deleteOld() {
        guestDao.deleteOldGuests();
    }
}
