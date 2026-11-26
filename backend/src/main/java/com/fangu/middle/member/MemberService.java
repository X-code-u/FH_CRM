package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.auth.AuthService;
import com.fangu.middle.auth.CurrentAccount;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.member.MemberQueryMapper.MemberVO;
import com.fangu.middle.org.Store;
import com.fangu.middle.org.StoreService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** 会员档案：手机号全品牌唯一，会员归属开卡门店 */
@Service
@RequiredArgsConstructor
public class MemberService {

    private static final String PHONE_REGEX = "^1[3-9]\\d{9}$";

    private final MemberMapper memberMapper;
    private final MemberQueryMapper queryMapper;
    private final StoreService storeService;
    private final AuthService authService;

    public PageResult<MemberVO> page(long pageNum, long pageSize, String keyword) {
        return PageResult.of(queryMapper.selectMemberPage(
                new Page<>(pageNum, pageSize), blankToNull(keyword)));
    }

    public Member requireMember(Long id) {
        Member member = memberMapper.selectById(id);
        if (member == null) {
            throw new BizException(40001, "会员不存在或无权访问");
        }
        return member;
    }

    /** 开卡收银使用：按手机号查本店可见会员，未建档返回 null */
    public Member findByPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return null;
        }
        return memberMapper.selectOne(Wrappers.<Member>lambdaQuery()
                .eq(Member::getPhone, phone.trim())
                .last("LIMIT 1"));
    }

    @Transactional
    public Long create(MemberReq req) {
        Long storeId = resolveStoreId(req.getStoreId());
        return createForStore(storeId, req).getId();
    }

    /** 开卡时复用：门店已确定，直接建档 */
    @Transactional
    public Member createForStore(Long storeId, MemberReq req) {
        Store store = storeService.getById(storeId);
        if (store == null) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        validate(req);
        String phone = req.getPhone().trim();
        Member exists = findByPhone(phone);
        if (exists != null) {
            return exists;
        }
        Member member = new Member();
        member.setMemberNo("MBT" + System.nanoTime() % 1_000_000_000L);
        member.setStoreId(storeId);
        member.setFranchiseeId(store.getFranchiseeId());
        member.setName(req.getName().trim());
        member.setPhone(phone);
        member.setGender(blankToNull(req.getGender()));
        member.setBirthday(req.getBirthday());
        member.setSource(blankToNull(req.getSource()));
        member.setBeautician(blankToNull(req.getBeautician()));
        member.setRemark(blankToNull(req.getRemark()));
        member.setStatus("ENABLED");
        member.setCreatedBy(authService.current().getUserId());
        try {
            memberMapper.insert(member);
        } catch (DuplicateKeyException e) {
            throw new BizException(40001, "该手机号已存在会员（全品牌唯一），请由原归属门店维护");
        }
        member.setMemberNo(String.format("MB%08d", member.getId()));
        memberMapper.updateById(member);
        return member;
    }

    @Transactional
    public void update(Long id, MemberReq req) {
        Member member = requireMember(id);
        if (req.getName() == null || req.getName().isBlank()) {
            throw new BizException(40001, "请填写会员姓名");
        }
        if (req.getBirthday() != null && req.getBirthday().isAfter(LocalDate.now())) {
            throw new BizException(40001, "生日不能晚于今天");
        }
        member.setName(req.getName().trim());
        member.setGender(blankToNull(req.getGender()));
        member.setBirthday(req.getBirthday());
        member.setSource(blankToNull(req.getSource()));
        member.setBeautician(blankToNull(req.getBeautician()));
        member.setRemark(blankToNull(req.getRemark()));
        memberMapper.updateById(member);
    }

    private void validate(MemberReq req) {
        if (req.getName() == null || req.getName().isBlank()) {
            throw new BizException(40001, "请填写会员姓名");
        }
        if (req.getPhone() == null || !req.getPhone().trim().matches(PHONE_REGEX)) {
            throw new BizException(40001, "请填写正确的 11 位手机号");
        }
        if (req.getBirthday() != null && req.getBirthday().isAfter(LocalDate.now())) {
            throw new BizException(40001, "生日不能晚于今天");
        }
    }

    /** 门店账号取自身门店；加盟商/总部账号须显式传门店并校验归属 */
    Long resolveStoreId(Long storeId) {
        CurrentAccount acc = authService.current();
        if (acc.getStoreId() != null) {
            return acc.getStoreId();
        }
        if (storeId == null) {
            throw new BizException(40001, "请选择门店");
        }
        Store store = storeService.getById(storeId);
        if (store == null) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        if ("ALL".equals(acc.getDataScope())) {
            return storeId;
        }
        if (acc.getFranchiseeId() != null && acc.getFranchiseeId().equals(store.getFranchiseeId())) {
            return storeId;
        }
        throw new BizException(40001, "门店不存在或无权访问");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Data
    public static class MemberReq {
        private Long storeId;
        private String name;
        private String phone;
        private String gender;
        private LocalDate birthday;
        private String source;
        private String beautician;
        private String remark;
    }
}
