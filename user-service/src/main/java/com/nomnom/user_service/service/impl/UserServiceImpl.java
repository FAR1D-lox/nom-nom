package com.nomnom.user_service.service.impl;

import java.util.stream.Stream;
import com.nomnom.UserRole;
import com.nomnom.NotificationMilestones;
import com.nomnom.UserModerationEvent;
import com.nomnom.SoftDeleteSettings;
import com.nomnom.UserRegisteredEvent;
import com.nomnom.user_service.SubscribeVision;
import com.nomnom.user_service.entity.OutboxEvent;
import com.nomnom.user_service.entity.SubscribeEntity;
import com.nomnom.user_service.entity.UserEntity;
import com.nomnom.user_service.exception.PrivateProfileException;
import com.nomnom.user_service.exception.SubscriptionExistsException;
import com.nomnom.user_service.exception.SubscriptionNotFoundException;
import com.nomnom.user_service.exception.UsernameTakenException;
import com.nomnom.user_service.mapper.RequestEditUserProfileDto;
import com.nomnom.user_service.mapper.ResponseUserProfileDto;
import com.nomnom.user_service.mapper.UserMapper;
import com.nomnom.user_service.repository.OutboxEventRepository;
import com.nomnom.user_service.repository.RemovedUserRepository;
import com.nomnom.user_service.repository.SubscribeRepository;
import com.nomnom.user_service.repository.UserRepository;
import com.nomnom.user_service.service.UserService;
import com.nomnom.user_service.exception.UserNotFoundException;
import com.nomnom.user_service.exception.SelfSubscriptionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final SubscribeRepository subscribeRepository;
    private final UserMapper userMapper;
    private final OutboxEventRepository outboxEventRepository;
    private final RemovedUserRepository removedUserRepository;

    @Override
    public ResponseUserProfileDto getProfile(Long userId) {
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("User with id = " + userId + " not found"));
        return userMapper.toUserProfileDto(user);
    }

    @Override
    public ResponseUserProfileDto getProfile(Long userId, Long viewerId, boolean canModerate) {
        ResponseUserProfileDto profile = getProfile(userId);
        if (profile.role() == UserRole.BANNED && !canModerate && !userId.equals(viewerId)) {
            throw new UserNotFoundException("User with id = " + userId + " not found");
        }
        return profile;
    }

    @Transactional
    @Override
    public ResponseUserProfileDto editProfile(
            Long userId,
            RequestEditUserProfileDto edit,
            boolean haveAllPermission) {
        userRepository.lockUser(userId);
        UserEntity user = userRepository.findById(userId)
            .orElseThrow(() -> new UserNotFoundException("User with id = " + userId + " not found"));

        if (user.getLoginName() != null && edit.username() != null && !user.getLoginName().equals(edit.username())) {
            throw new AccessDeniedException("Use the authorization profile endpoint to edit the login name");
        }
        boolean usernameChanged = user.getLoginName() == null && edit.username() != null
                && !user.getUsername().equals(edit.username());
        if (usernameChanged && userRepository.existsByUsername(edit.username())) {
            throw new UsernameTakenException("Username " + edit.username() + " has already taken by someone");
        }

        if (!haveAllPermission && edit.role() != null && !user.getEffectiveRole().equals(edit.role())) {
            throw new AccessDeniedException("You cannot change your role");
        }

        if (haveAllPermission && (edit.role() == UserRole.BANNED || edit.role() == UserRole.REMOVED)
                && edit.role() != user.getEffectiveRole()) {
            throw new AccessDeniedException("Use account moderation to change this status");
        }
        if (haveAllPermission && edit.subscribeVision() != null && !user.getSubscribeVision().equals(edit.subscribeVision())) {
            throw new AccessDeniedException("You cannot infringe upon a user's freedom");
        }

        UserEntity editedUser = UserEntity
                .builder()
                .id(user.getId())
                .username(usernameChanged ? edit.username() : user.getUsername())
                .loginName(user.getLoginName())
                .mail(user.getMail())
                .profileEventId(user.getProfileEventId())
                .role(user.getRole())
                .banned(user.isBanned())
                .moderationEventId(user.getModerationEventId())
                .subscribersCount(user.getSubscribersCount())
                .subscribeVision(edit.subscribeVision() == null ? user.getSubscribeVision() : edit.subscribeVision())
                .subscriptionsCount(user.getSubscriptionsCount())
                .build();

        UserEntity saved = usernameChanged ? userRepository.saveAndFlush(editedUser) : userRepository.save(editedUser);
        if (usernameChanged) {
            enqueueUserSearchChange(userId, edit.username(), editedUser.isBanned());
        }
        return userMapper.toUserProfileDto(saved);
    }

    @Override
    public List<ResponseUserProfileDto> getAllProfiles() { //Удалить потом
        return userRepository.findAll().stream().map(userMapper::toUserProfileDto).toList();
    }

    @Override
    public List<ResponseUserProfileDto> getSubscribers(
            Long userId,
            Integer pageSize,
            Integer pageNumber
    ) {
        if (!userRepository.existsById(userId)) {
            throw new UserNotFoundException("User with id = " + userId + " not found");
        }

        pageSize = pageSize != null ? pageSize : 100;
        pageNumber = pageNumber != null ? pageNumber : 0;
        Pageable pageable = Pageable.ofSize(pageSize).withPage(pageNumber);

        List<UserEntity> subscribers = subscribeRepository.findSubscribersById(userId, pageable);

        return subscribers.stream().map(userMapper::toUserProfileDto).toList();
    }

    @Override
    public List<ResponseUserProfileDto> getSubscriptions(
            Long checkingId,
            Long checkedId,
            Integer pageSize,
            Integer pageNumber
    ) {
        UserEntity user = userRepository.findById(checkedId)
                .orElseThrow(() -> new UserNotFoundException("User with id = " + checkedId + " not found"));

        if (!checkingId.equals(checkedId) && SubscribeVision.INVISIBLE.equals(user.getSubscribeVision()))
            throw new PrivateProfileException(
                    "You don't have permission to see user's subscriptions with id = " + checkedId);

        pageSize = pageSize != null ? pageSize : 50;
        pageNumber = pageNumber != null ? pageNumber : 0;
        Pageable pageable = Pageable.ofSize(pageSize).withPage(pageNumber);

        List<UserEntity> subscriptions = subscribeRepository.findSubscriptionsById(checkedId, pageable);
        return subscriptions.stream().map(userMapper::toUserProfileDto).toList();
    }

    @Override
    @Transactional
    public void addSubscription(Long myId, Long otherId) {
        userRepository.lockUser(Math.min(myId, otherId));
        userRepository.lockUser(Math.max(myId, otherId));
        if (!userRepository.existsById(myId)) {
            throw new UserNotFoundException("User with id = " + myId + " not found");
        }
        if (!userRepository.existsById(otherId)) {
            throw new UserNotFoundException("User with id = " + otherId + " not found");
        }

        if (subscribeRepository.existsBySubscriberIdAndSubscriptionId(myId, otherId)) {
            throw new SubscriptionExistsException("Subscription from " + myId + " to " + otherId + " has already exists");
        }

        if (myId.equals(otherId))
            throw new SelfSubscriptionException("User cannot subscribe to themselves");

        userRepository.incrementSubscribersCount(otherId);
        userRepository.readSubscribersCount(otherId).ifPresent(current ->
                enqueueSubscriberMilestones(otherId, current - 1, current));
        userRepository.incrementSubscriptionsCount(myId);
        SubscribeEntity subscription = SubscribeEntity
                .builder()
                .subscriberId(myId)
                .subscriptionId(otherId)
                .build();
        subscribeRepository.save(subscription);

    }

    @Override
    @Transactional
    public void removeSubscription(Long myId, Long otherId) {
        userRepository.lockUser(Math.min(myId, otherId));
        userRepository.lockUser(Math.max(myId, otherId));
        if (!userRepository.existsById(myId)) {
            throw new UserNotFoundException("User with id = " + myId + " not found");
        }
        if (!userRepository.existsById(otherId)) {
            throw new UserNotFoundException("User with id = " + otherId + " not found");
        }
        if (!subscribeRepository.existsBySubscriberIdAndSubscriptionId(myId, otherId))
            throw new SubscriptionNotFoundException("Subscription from " + myId + " to " + otherId + " not found");
        userRepository.decrementSubscribersCount(otherId);
        userRepository.decrementSubscriptionsCount(myId);
        subscribeRepository.deleteBySubscriberIdAndSubscriptionId(myId, otherId);
    }

    @Override
    @Transactional
    public void createUserProfile(UserRegisteredEvent event) {
        userRepository.lockUser(event.id());
        if (removedUserRepository.existsById(event.id())) {
            return;
        }
        if (userRepository.existsById(event.id())) {
            if (event.eventId() != null && event.mail() != null) {
                UserEntity user = userRepository.findById(event.id()).orElseThrow();
                if (user.getProfileEventId() == null || user.getProfileEventId() < event.eventId()) {
                    user.setLoginName(event.username());
                    user.setMail(event.mail());
                    user.setProfileEventId(event.eventId());
                    enqueueUserSearchChange(user.getId(), user.getProfileUsername(), user.isBanned());
                }
            }
            return;
        }
        UserEntity user = UserEntity
                .builder()
                .id(event.id())
                .username(event.mail() != null && userRepository.existsByUsername(event.username())
                        ? UUID.randomUUID().toString() : event.username())
                .loginName(event.mail() == null ? null : event.username())
                .mail(event.mail())
                .profileEventId(event.eventId())
                .role(event.role())
                .subscribeVision(SubscribeVision.VISIBLE)
                .build();
        userRepository.save(user);
        enqueueUserSearchChange(event.id(), event.username());
    }

    @Override
    @Transactional
    public void removeProfile(Long userId) {
        userRepository.lockUser(userId);
        Instant deadline = Instant.now().plus(SoftDeleteSettings.RETENTION_PERIOD);
        if (userRepository.markRemoved(userId, deadline) == 0) {
            if (removedUserRepository.existsById(userId)) {
                return;
            }
            throw new UserNotFoundException("User with id = " + userId + " not found");
        }

        removedUserRepository.markRemoved(userId);
        subscribeRepository.markRemovedByUser(userId, deadline);

        OutboxEvent event = new OutboxEvent();
        event.setAggregateId(userId);
        event.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        event.setEventType(OutboxEvent.USER_REMOVED);
        outboxEventRepository.save(event);
        userRepository.recordDeletionId(userId, event.getId());
        enqueueUserSearchChange(userId, null);
    }

    @Override
    @Transactional
    public void restoreProfile(Long userId, Long deletionId) {
        Stream.concat(Stream.of(userId), subscribeRepository.findLinkedUserIds(userId).stream())
                .distinct().sorted().forEach(userRepository::lockUser);
        if (userRepository.restoreUser(userId, deletionId) != 0) {
            removedUserRepository.deleteById(userId);
            subscribeRepository.restoreEligibleSubscriptions(userId).forEach(change ->
                    enqueueSubscriberMilestones(change.getUserId(), change.getPreviousCount(), change.getCurrentCount()));
            userRepository.findById(userId).ifPresent(user ->
                    enqueueUserSearchChange(user.getId(), user.getProfileUsername(), user.isBanned()));
        }
    }

    private void enqueueSubscriberMilestones(Long userId, long previous, long current) {
        NotificationMilestones.crossed(previous, current).forEach(threshold ->
                outboxEventRepository.enqueueMilestone(userId, userId, threshold,
                        "You reached " + threshold + " followers"));
    }

    private void enqueueUserSearchChange(Long userId, String username) {
        enqueueUserSearchChange(userId, username, false);
    }

    private void enqueueUserSearchChange(Long userId, String username, boolean banned) {
        OutboxEvent event = new OutboxEvent();
        event.setAggregateId(userId);
        event.setAggregateType(OutboxEvent.AGGREGATE_TYPE);
        event.setEventType(OutboxEvent.USER_SEARCH_CHANGED);
        event.setSearchBanned(banned);
        event.setSearchUsername(username);
        outboxEventRepository.save(event);
    }

    @Override
    @Transactional
    public void applyModeration(UserModerationEvent event) {
        userRepository.lockUser(event.userId());
        if (userRepository.applyModeration(event.userId(), event.banned(), event.eventId()) != 0) {
            userRepository.findById(event.userId()).ifPresent(user ->
                    enqueueUserSearchChange(user.getId(), user.getProfileUsername(), user.isBanned()));
        }
    }
}
