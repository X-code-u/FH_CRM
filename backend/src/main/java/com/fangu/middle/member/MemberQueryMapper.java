package com.fangu.middle.member;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.Data;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** 会员卡模块查询：归属条件由数据权限拦截器在 SQL 层追加 */
@Mapper
public interface MemberQueryMapper {

    @Select("<script>"
            + "SELECT m.id, m.member_no AS memberNo, m.store_id AS storeId, s.name AS storeName, "
            + "m.name, m.phone, m.gender, m.birthday, m.source, m.beautician, m.remark, m.status, "
            + "m.created_at AS createdAt, "
            + "(SELECT COUNT(*) FROM member_card c WHERE c.member_id = m.id) AS cardCount "
            + "FROM member m LEFT JOIN store s ON s.id = m.store_id "
            + "WHERE 1 = 1 "
            + "<if test='keyword != null and keyword != \"\"'>"
            + "AND (m.name LIKE CONCAT('%', #{keyword}, '%') "
            + "OR m.phone LIKE CONCAT('%', #{keyword}, '%') "
            + "OR m.member_no LIKE CONCAT('%', #{keyword}, '%')) "
            + "</if>"
            + "ORDER BY m.id DESC"
            + "</script>")
    IPage<MemberVO> selectMemberPage(IPage<MemberVO> page, @Param("keyword") String keyword);

    @Select("<script>"
            + "SELECT c.id, c.card_no AS cardNo, c.member_id AS memberId, c.member_name AS memberName, "
            + "c.member_phone AS memberPhone, c.store_id AS storeId, s.name AS storeName, "
            + "c.product_id AS productId, c.product_name AS productName, c.card_type AS cardType, "
            + "c.face_price AS facePrice, c.init_amount AS initAmount, c.init_gift_amount AS initGiftAmount, "
            + "c.balance, c.total_times AS totalTimes, c.gift_times AS giftTimes, "
            + "c.remain_times AS remainTimes, c.remain_gift_times AS remainGiftTimes, "
            + "CASE WHEN c.status = 'ACTIVE' AND c.expire_date IS NOT NULL AND c.expire_date &lt; CURDATE() "
            + "THEN 'EXPIRED' ELSE c.status END AS status, "
            + "c.expire_date AS expireDate, c.opened_at AS openedAt, c.remark "
            + "FROM member_card c LEFT JOIN store s ON s.id = c.store_id "
            + "WHERE 1 = 1 "
            + "<if test='cardNo != null and cardNo != \"\"'>AND c.card_no LIKE CONCAT('%', #{cardNo}, '%') </if>"
            + "<if test='phone != null and phone != \"\"'>AND c.member_phone LIKE CONCAT('%', #{phone}, '%') </if>"
            + "<if test='status == \"EXPIRED\"'>AND c.status = 'ACTIVE' AND c.expire_date IS NOT NULL AND c.expire_date &lt; CURDATE() </if>"
            + "<if test='status != null and status != \"\" and status != \"EXPIRED\"'>AND c.status = #{status} </if>"
            + "ORDER BY c.id DESC"
            + "</script>")
    IPage<CardVO> selectCardPage(IPage<CardVO> page,
                                 @Param("cardNo") String cardNo,
                                 @Param("phone") String phone,
                                 @Param("status") String status);

    @Select("SELECT id, flow_type AS flowType, times_change AS timesChange, "
            + "gift_times_change AS giftTimesChange, amount_change AS amountChange, "
            + "balance_after AS balanceAfter, remain_times_after AS remainTimesAfter, "
            + "remain_gift_times_after AS remainGiftTimesAfter, service_name AS serviceName, "
            + "beautician, biz_no AS bizNo, remark, created_at AS createdAt "
            + "FROM member_card_flow WHERE card_id = #{cardId} ORDER BY id DESC")
    List<FlowVO> selectFlows(@Param("cardId") Long cardId);

    @Data
    class MemberVO {
        private Long id;
        private String memberNo;
        private Long storeId;
        private String storeName;
        private String name;
        private String phone;
        private String gender;
        private LocalDate birthday;
        private String source;
        private String beautician;
        private String remark;
        private String status;
        private Long cardCount;
        private OffsetDateTime createdAt;
    }

    @Data
    class CardVO {
        private Long id;
        private String cardNo;
        private Long memberId;
        private String memberName;
        private String memberPhone;
        private Long storeId;
        private String storeName;
        private Long productId;
        private String productName;
        private String cardType;
        private BigDecimal facePrice;
        private BigDecimal initAmount;
        private BigDecimal initGiftAmount;
        private BigDecimal balance;
        private Integer totalTimes;
        private Integer giftTimes;
        private Integer remainTimes;
        private Integer remainGiftTimes;
        private String status;
        private LocalDate expireDate;
        private OffsetDateTime openedAt;
        private String remark;
    }

    @Data
    class FlowVO {
        private Long id;
        private String flowType;
        private Integer timesChange;
        private Integer giftTimesChange;
        private BigDecimal amountChange;
        private BigDecimal balanceAfter;
        private Integer remainTimesAfter;
        private Integer remainGiftTimesAfter;
        private String serviceName;
        private String beautician;
        private String bizNo;
        private String remark;
        private OffsetDateTime createdAt;
    }
}
