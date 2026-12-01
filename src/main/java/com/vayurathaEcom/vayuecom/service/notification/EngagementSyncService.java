package com.vayurathaEcom.vayuecom.service.notification;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos;
import com.vayurathaEcom.vayuecom.enitity.UserEngagementItem;
import com.vayurathaEcom.vayuecom.enums.ItemType;
import com.vayurathaEcom.vayuecom.enums.Source;
import com.vayurathaEcom.vayuecom.repository.notification.UserEngagementItemRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.vayurathaEcom.vayuecom.DTO.notification.NotificationDtos.SyncItem;

@Service
@RequiredArgsConstructor(onConstructor_ = @Autowired)
public class EngagementSyncService {
    private static final int MAX_ITEMS=200;
    private final UserEngagementItemRepository repository;

    @Transactional
    public void sync(Long userId, NotificationDtos.EngagementSyncRequest request){
        if(request.cart()!=null){
            applySnapshot(userId, Source.CART,request.cart());
        }

        if(request.wishlist()!=null){
            applySnapshot(userId,Source.WISHLIST,request.wishlist());
        }
    }

    private void applySnapshot(Long userId, Source source, List<SyncItem> incoming){
        Map<String, SyncItem> desired=new LinkedHashMap<>();
        Map<String, ItemType> types=new LinkedHashMap<>();

        for(SyncItem item:incoming.stream().limit(MAX_ITEMS).toList()){
            if (item == null || item.id() == null || item.id().isBlank()) {
                continue;
            }
            ItemType type = parseType(item.type());
            if (type == null) {
                continue;
            }
            String key = type.name() + ":" + item.id().trim();
            desired.put(key, item);
            types.put(key, type);
        }

        List<UserEngagementItem> existing = repository.findByUserIdAndSource(userId, source);
        List<UserEngagementItem> toDelete = new ArrayList<>();

        for (UserEngagementItem row : existing) {
            String key = row.getItemType().name() + ":" + row.getItemId();
            SyncItem match = desired.remove(key);
            if (match == null) {
                toDelete.add(row);
            } else {
                row.setItemName(trim(match.name(), 300));
                row.setQuantity(match.quantity());
            }
        }

        repository.deleteAll(toDelete);
        List<UserEngagementItem> toInsert = new ArrayList<>();

        desired.forEach((key, item) -> {
            UserEngagementItem row = new UserEngagementItem();
            row.setUserId(userId);
            row.setSource(source);
            row.setItemType(types.get(key));
            row.setItemId(trim(item.id(), 100));
            row.setItemName(trim(item.name(), 300));
            row.setQuantity(item.quantity());
            toInsert.add(row);
        });
        repository.saveAll(toInsert);
    }

    private ItemType parseType(String raw) {
        if (raw == null) {
            return null;
        }
        return switch (raw.trim().toLowerCase()) {
            case "product", "products" -> ItemType.PRODUCT;
            case "service", "services" -> ItemType.SERVICE;
            case "course", "courses" -> ItemType.COURSE;
            default -> null;
        };
    }

    private String trim(String value, int max) {
        if (value == null) {
            return null;
        }
        String v = value.trim();
        return v.length() > max ? v.substring(0, max) : v;
    }
}
