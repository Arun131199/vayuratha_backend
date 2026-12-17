package com.vayurathaEcom.vayuecom.serviceImpl;

import com.vayurathaEcom.vayuecom.DTO.request.UserAddressRequest;
import com.vayurathaEcom.vayuecom.DTO.response.ApiResponseDto;
import com.vayurathaEcom.vayuecom.DTO.response.UserAddressResponse;
import com.vayurathaEcom.vayuecom.enitity.AddressEntity;
import com.vayurathaEcom.vayuecom.repository.UserAddressRepository;
import com.vayurathaEcom.vayuecom.service.UserAddressService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Slf4j
@RequiredArgsConstructor
public class UserAddressServiceImpl implements UserAddressService {
    private final UserAddressRepository repo;
    private static final int MAX_ADDRESSES = 5;

    @Override
    @Transactional
    public ApiResponseDto<?> addAddress(Long userId, UserAddressRequest request) {
        long count = repo.countByUserId(userId);
        if (count >= MAX_ADDRESSES) {
            return error(400,
                    "Maximum " + MAX_ADDRESSES +
                            " addresses allowed. " +
                            "Please delete one to add new");
        }

        boolean isFirstAddress = count == 0;
        boolean shouldBeDefault =
                request.isDefault() || isFirstAddress;
        if (shouldBeDefault) {
            repo.resetAllDefaults(userId);
        }

        AddressEntity address = AddressEntity.builder()
                .addressId(String.format(
                        "ADDR%06d", repo.count() + 1))
                .userId(userId)
                .addressType(request.getAddressType())
                .fullName(request.getFullName())
                .mobile(request.getMobile())
                .address(request.getAddress())
                .city(request.getCity())
                .state(request.getState())
                .postalCode(request.getPostalCode())
                .country(request.getCountry() != null
                        ? request.getCountry() : "India")
                .landmark(request.getLandmark())
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .isDefault(shouldBeDefault)
                .build();

        AddressEntity saved = repo.save(address);

        log.info("Address added: user={} label={}",
                userId, request.getAddressType());

        return success(201,
                "Address added successfully" +
                        (shouldBeDefault
                                ? " and set as default" : ""),
                toResponse(saved));
    }

    @Override
    @Transactional
    public ApiResponseDto<?> updateAddress(Long userId, Long addressId, UserAddressRequest request) {
        AddressEntity address =
                repo.findByIdAndUserId(
                        addressId, userId).orElse(null);

        if (address == null) {
            return error(404,
                    "Address not found");
        }
        if (request.isDefault() &&
                !address.isDefault()) {
            repo.resetAllDefaults(userId);
        }

        address.setAddressType(request.getAddressType());
        address.setFullName(request.getFullName());
        address.setMobile(request.getMobile());
        address.setAddress(request.getAddress());
        address.setCity(request.getCity());
        address.setState(request.getState());
        address.setPostalCode(
                request.getPostalCode());
        address.setCountry(
                request.getCountry() != null
                        ? request.getCountry() : "India");
        address.setLandmark(request.getLandmark());
        address.setLatitude(request.getLatitude());
        address.setLongitude(request.getLongitude());
        address.setDefault(request.isDefault());

        AddressEntity updated = repo.save(address);

        log.info("Address updated: id={} user={}",
                addressId, userId);

        return success(200,
                "Address updated successfully",
                toResponse(updated));
    }

    @Override
    public ApiResponseDto<?> deleteAddress(Long userId, Long addressId) {
        AddressEntity address =
                repo.findByIdAndUserId(
                        addressId, userId).orElse(null);

        if (address == null) {
            return error(404,
                    "Address not found");
        }

        boolean wasDefault = address.isDefault();
        repo.delete(address);

        if (wasDefault) {
            List<AddressEntity> remaining =
                    repo.findByUserIdOrderByIsDefaultDescCreatedAtDesc(
                            userId);
            if (!remaining.isEmpty()) {
                remaining.get(0)
                        .setDefault(true);
                repo.save(remaining.get(0));
            }
        }

        log.info("Address deleted: id={} user={}",
                addressId, userId);

        return success(200,
                "Address deleted successfully",
                null);
    }

    @Override
    public ApiResponseDto<?> getUserAddresses(Long userId) {
        List<AddressEntity> addresses =
                repo.findByUserIdOrderByIsDefaultDescCreatedAtDesc(
                        userId);

        if (addresses.isEmpty()) {
            return success(200,
                    "No addresses found",
                    List.of());
        }

        return success(200,
                "Addresses: " + addresses.size(),
                addresses.stream()
                        .map(this::toResponse)
                        .toList());
    }

    @Override
    public ApiResponseDto<?> getAddressById(Long userId, Long addressId) {
        AddressEntity address =
                repo.findByIdAndUserId(
                        addressId, userId).orElse(null);

        if (address == null) {
            return error(404,
                    "Address not found");
        }

        return success(200,
                "Address found",
                toResponse(address));
    }

    @Override
    public ApiResponseDto<?> setDefaultAddress(Long userId, Long addressId) {
        AddressEntity address =
                repo.findByIdAndUserId(
                        addressId, userId).orElse(null);

        if (address == null) {
            return error(404,
                    "Address not found");
        }

        if (address.isDefault()) {
            return success(200,
                    "This is already your " +
                            "default address",
                    toResponse(address));
        }

        // Reset all → set new default
        repo.resetAllDefaults(userId);
        address.setDefault(true);
        repo.save(address);

        log.info("Default set: id={} user={}",
                addressId, userId);

        return success(200,
                "Default address updated to '" +
                        address.getAddressType() + "'",
                toResponse(address));
    }

    @Override
    public ApiResponseDto<?> getDefaultAddress(Long userId) {
        AddressEntity address =
                repo.findByUserIdAndIsDefaultTrue(
                        userId).orElse(null);

        if (address == null) {
            return error(404,
                    "No default address set");
        }

        return success(200,
                "Default address found",
                toResponse(address));
    }

    private UserAddressResponse toResponse(
            AddressEntity a) {
        return UserAddressResponse.builder()
                .id(a.getId())
                .userId(a.getUserId())
                .addressId(a.getAddressId())
                .addressType(a.getAddressType())
                .fullName(a.getFullName())
                .mobile(a.getMobile())
                .address(a.getAddress())
                .city(a.getCity())
                .state(a.getState())
                .postalCode(a.getPostalCode())
                .country(a.getCountry())
                .landmark(a.getLandmark())
                .latitude(a.getLatitude())
                .longitude(a.getLongitude())
                .isDefault(a.isDefault())
                .createdAt(a.getCreatedAt())
                .build();
    }

    private ApiResponseDto<?> success(
            int code, String msg, Object data) {
        return ApiResponseDto.builder()
                .success(true).statusCode(code)
                .message(msg).data(data).build();
    }

    private ApiResponseDto<?> error(
            int code, String msg) {
        return ApiResponseDto.builder()
                .success(false).statusCode(code)
                .message(msg).build();
    }
}
