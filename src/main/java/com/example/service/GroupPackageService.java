package com.example.service;

import com.example.dto.GroupPackageCreateDTO;
import com.example.dto.GroupPackageOrderCreateDTO;
import com.example.dto.GroupPackageOrderPayDTO;
import com.example.vo.CouponVO;
import com.example.vo.GroupPackageOrderVO;
import com.example.vo.GroupPackageVO;

import java.util.List;

public interface GroupPackageService {

    GroupPackageVO create(GroupPackageCreateDTO dto, Long userId);

    GroupPackageVO getPackage(Long packageId);

    List<GroupPackageVO> listByMerchant(Long merchantId);

    List<GroupPackageVO> listManage(Long merchantId, Long userId);

    void offline(Long packageId, Long userId);

    GroupPackageOrderVO createOrder(Long packageId, Long userId);

    GroupPackageOrderVO createOrder(Long packageId, Long userId, GroupPackageOrderCreateDTO dto);

    List<GroupPackageOrderVO> listOrders(Long userId);

    List<GroupPackageOrderVO> listMerchantOrders(Long merchantId, Long userId);

    GroupPackageOrderVO getOrder(Long orderId, Long userId);

    List<CouponVO> listUsableCoupons(Long orderId, Long userId);

    List<CouponVO> listUsableCouponsByPackage(Long packageId, Long userId);

    GroupPackageOrderVO payOrder(Long orderId, Long userId, GroupPackageOrderPayDTO dto);

    GroupPackageOrderVO cancelOrder(Long orderId, Long userId);

    GroupPackageOrderVO verifyOrder(Long orderId, Long userId);

    GroupPackageOrderVO verifyOrderByCode(String verifyCode, Long userId);

    void cancelExpiredOrder(Long orderId);
}
