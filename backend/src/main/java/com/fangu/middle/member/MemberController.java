package com.fangu.middle.member;

import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.annotation.SaMode;
import com.fangu.middle.audit.Audit;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.common.R;
import com.fangu.middle.datascope.DataScope;
import com.fangu.middle.member.MemberQueryMapper.MemberVO;
import com.fangu.middle.member.MemberService.MemberReq;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 会员档案：手机号全品牌唯一，建档后可作为开卡收银的顾客主体 */
@RestController
@RequestMapping("/member")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/page")
    public R<PageResult<MemberVO>> page(MemberQuery query) {
        return R.ok(memberService.page(query.getPageNum(), query.getPageSize(), query.getKeyword()));
    }

    /** 开卡收银按手机号带出已有会员（仅返回数据范围内可见会员） */
    @SaCheckRole(value = {"HQ_ADMIN", "HQ_OPS", "HQ_FIN", "FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @GetMapping("/by-phone")
    public R<Member> byPhone(@RequestParam String phone) {
        return R.ok(memberService.findByPhone(phone));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_SAVE")
    @PostMapping
    public R<Long> create(@RequestBody MemberReq req) {
        return R.ok(memberService.create(req));
    }

    @SaCheckRole(value = {"FRANCHISEE_ADMIN", "STORE_OP"}, mode = SaMode.OR)
    @DataScope
    @Audit(type = "MEMBER_UPDATE")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @RequestBody MemberReq req) {
        memberService.update(id, req);
        return R.ok(null);
    }

    @Data
    public static class MemberQuery {
        private long pageNum = 1;
        private long pageSize = 10;
        private String keyword;
    }
}
