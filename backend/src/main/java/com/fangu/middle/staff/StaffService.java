package com.fangu.middle.staff;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fangu.middle.auth.AuthService;
import com.fangu.middle.auth.CurrentAccount;
import com.fangu.middle.common.BizException;
import com.fangu.middle.common.PageResult;
import com.fangu.middle.org.Store;
import com.fangu.middle.org.StoreService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 门店人员：店长与美容师，供核销时选择与业绩统计使用 */
@Service
@RequiredArgsConstructor
public class StaffService {

    private final StoreStaffMapper staffMapper;
    private final StaffQueryMapper queryMapper;
    private final StoreService storeService;
    private final AuthService authService;

    public PageResult<StaffVO> page(long pageNum, long pageSize, String keyword,
                                    String roleType, String status) {
        return PageResult.of(queryMapper.selectPage(
                new Page<>(pageNum, pageSize),
                blankToNull(keyword), blankToNull(roleType), blankToNull(status)));
    }

    @Transactional
    public Long create(StaffReq req) {
        Long storeId = resolveStoreId(req.getStoreId());
        Store store = storeService.getById(storeId);
        if (store == null) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        validate(req);
        ensureUniqueName(storeId, req.getStaffName().trim(), null);

        StoreStaff staff = new StoreStaff();
        staff.setStoreId(storeId);
        staff.setFranchiseeId(store.getFranchiseeId());
        staff.setStaffName(req.getStaffName().trim());
        staff.setRoleType(normalizeRole(req.getRoleType()));
        staff.setPhone(blankToNull(req.getPhone()));
        staff.setStatus("ENABLED");
        staffMapper.insert(staff);
        return staff.getId();
    }

    @Transactional
    public void update(Long id, StaffReq req) {
        StoreStaff staff = requireStaff(id);
        validate(req);
        ensureUniqueName(staff.getStoreId(), req.getStaffName().trim(), id);

        staff.setStaffName(req.getStaffName().trim());
        staff.setRoleType(normalizeRole(req.getRoleType()));
        staff.setPhone(blankToNull(req.getPhone()));
        staff.setUpdatedAt(null);
        staffMapper.updateById(staff);
    }

    public void changeStatus(Long id, boolean enabled) {
        StoreStaff staff = requireStaff(id);
        staff.setStatus(enabled ? "ENABLED" : "DISABLED");
        staff.setUpdatedAt(null);
        staffMapper.updateById(staff);
    }

    private StoreStaff requireStaff(Long id) {
        StoreStaff staff = staffMapper.selectById(id);
        if (staff == null) {
            throw new BizException(40001, "人员不存在或无权访问");
        }
        return staff;
    }

    private void validate(StaffReq req) {
        if (req.getStaffName() == null || req.getStaffName().isBlank()) {
            throw new BizException(40001, "请填写人员姓名");
        }
    }

    private void ensureUniqueName(Long storeId, String name, Long excludeId) {
        StoreStaff exists = staffMapper.selectOne(Wrappers.<StoreStaff>lambdaQuery()
                .eq(StoreStaff::getStoreId, storeId)
                .eq(StoreStaff::getStaffName, name)
                .last("LIMIT 1"));
        if (exists != null && !exists.getId().equals(excludeId)) {
            throw new BizException(40001, "该门店已存在同名人员");
        }
    }

    private String normalizeRole(String roleType) {
        return "MANAGER".equals(roleType) ? "MANAGER" : "BEAUTICIAN";
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /** 门店账号取自身门店；加盟商账号须显式传门店并校验归属 */
    private Long resolveStoreId(Long storeId) {
        CurrentAccount acc = authService.current();
        if (acc.getStoreId() != null) {
            return acc.getStoreId();
        }
        if (storeId == null) {
            throw new BizException(40001, "请选择门店");
        }
        Store store = storeService.getById(storeId);
        if (store == null || acc.getFranchiseeId() == null
                || !acc.getFranchiseeId().equals(store.getFranchiseeId())) {
            throw new BizException(40001, "门店不存在或无权访问");
        }
        return storeId;
    }

    @Data
    public static class StaffReq {
        private Long storeId;
        private String staffName;
        /** MANAGER 店长 / BEAUTICIAN 美容师 */
        private String roleType;
        private String phone;
    }

    @Data
    public static class StatusReq {
        private boolean enabled;
    }
}
