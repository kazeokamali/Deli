package com.example.takeout.server.ordering.internal;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.example.takeout.common.BusinessException;
import com.example.takeout.common.ErrorCode;
import com.example.takeout.model.address.UserAddress;
import com.example.takeout.model.address.UserAddressRequest;
import com.example.takeout.model.address.UserAddressResponse;
import com.example.takeout.server.ordering.internal.UserAddressMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@Transactional(readOnly = true)
public class UserAddressService {
    private static final long MAX_ADDRESSES_PER_USER = 20;

    private final UserAddressMapper userAddressMapper;

    public UserAddressService(UserAddressMapper userAddressMapper) {
        this.userAddressMapper = userAddressMapper;
    }

    public List<UserAddressResponse> findAll(long userId) {
        return userAddressMapper.selectList(Wrappers.<UserAddress>lambdaQuery()
                        .eq(UserAddress::getUserId, userId)
                        .orderByDesc(UserAddress::getIsDefault)
                        .orderByDesc(UserAddress::getUpdatedAt)
                        .orderByDesc(UserAddress::getId))
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public UserAddressResponse findById(long userId, long id) {
        return toResponse(requireOwnedAddress(userId, id));
    }

    @Transactional
    public UserAddressResponse create(long userId, UserAddressRequest request) {
        long addressCount = countForUser(userId);
        if (addressCount >= MAX_ADDRESSES_PER_USER) {
            throw new BusinessException(ErrorCode.CONFLICT, "address book limit reached");
        }

        LocalDateTime now = LocalDateTime.now();
        boolean makeDefault = addressCount == 0 || request.isDefault();
        if (makeDefault) {
            clearDefault(userId, now);
        }
        UserAddress address = new UserAddress();
        address.setUserId(userId);
        applyRequest(address, request);
        address.setIsDefault(makeDefault);
        address.setCreatedAt(now);
        address.setUpdatedAt(now);
        userAddressMapper.insert(address);
        return toResponse(requireOwnedAddress(userId, address.getId()));
    }

    @Transactional
    public UserAddressResponse update(long userId, long id, UserAddressRequest request) {
        UserAddress address = requireOwnedAddress(userId, id);
        if (Boolean.TRUE.equals(address.getIsDefault()) && !request.isDefault()) {
            throw new BusinessException(
                    ErrorCode.CONFLICT,
                    "default address cannot be unset directly"
            );
        }

        LocalDateTime now = LocalDateTime.now();
        if (request.isDefault()) {
            clearDefault(userId, now);
        }
        applyRequest(address, request);
        address.setIsDefault(request.isDefault());
        address.setUpdatedAt(now);
        userAddressMapper.updateById(address);
        return toResponse(requireOwnedAddress(userId, id));
    }

    @Transactional
    public UserAddressResponse setDefault(long userId, long id) {
        UserAddress address = requireOwnedAddress(userId, id);
        LocalDateTime now = LocalDateTime.now();
        clearDefault(userId, now);
        address.setIsDefault(true);
        address.setUpdatedAt(now);
        userAddressMapper.updateById(address);
        return toResponse(requireOwnedAddress(userId, id));
    }

    @Transactional
    public void delete(long userId, long id) {
        UserAddress address = requireOwnedAddress(userId, id);
        userAddressMapper.deleteById(id);
        if (Boolean.TRUE.equals(address.getIsDefault())) {
            UserAddress replacement = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                    .eq(UserAddress::getUserId, userId)
                    .orderByDesc(UserAddress::getUpdatedAt)
                    .orderByDesc(UserAddress::getId)
                    .last("LIMIT 1"));
            if (replacement != null) {
                replacement.setIsDefault(true);
                replacement.setUpdatedAt(LocalDateTime.now());
                userAddressMapper.updateById(replacement);
            }
        }
    }

    private UserAddress requireOwnedAddress(long userId, long id) {
        UserAddress address = userAddressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getId, id)
                .eq(UserAddress::getUserId, userId));
        if (address == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "address not found");
        }
        return address;
    }

    private long countForUser(long userId) {
        return userAddressMapper.selectCount(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId));
    }

    private void clearDefault(long userId, LocalDateTime now) {
        userAddressMapper.update(
                null,
                Wrappers.<UserAddress>lambdaUpdate()
                        .eq(UserAddress::getUserId, userId)
                        .eq(UserAddress::getIsDefault, true)
                        .set(UserAddress::getIsDefault, false)
                        .set(UserAddress::getUpdatedAt, now)
        );
    }

    private void applyRequest(UserAddress address, UserAddressRequest request) {
        address.setLabel(normalizedNullable(request.label()));
        address.setReceiverName(request.receiverName().trim());
        address.setPhone(request.phone().trim());
        address.setProvince(request.province().trim());
        address.setCity(request.city().trim());
        address.setDistrict(request.district().trim());
        address.setDetail(request.detail().trim());
    }

    private String normalizedNullable(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private UserAddressResponse toResponse(UserAddress address) {
        return new UserAddressResponse(
                address.getId(),
                address.getLabel(),
                address.getReceiverName(),
                address.getPhone(),
                address.getProvince(),
                address.getCity(),
                address.getDistrict(),
                address.getDetail(),
                address.getIsDefault(),
                address.getCreatedAt(),
                address.getUpdatedAt()
        );
    }
}
