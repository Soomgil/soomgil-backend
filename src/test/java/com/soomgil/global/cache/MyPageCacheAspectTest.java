package com.soomgil.global.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.soomgil.global.security.CurrentUser;
import com.soomgil.global.security.CurrentUserProvider;
import com.soomgil.place.api.dto.PlaceProvider;
import com.soomgil.place.application.port.TourismPlaceFeedClient;
import com.soomgil.preference.application.command.dto.UnsavePlaceCommand;
import com.soomgil.preference.application.command.handler.SavedPlaceService;
import com.soomgil.preference.application.query.handler.PreferenceQueryService;
import com.soomgil.preference.infrastructure.persistence.mapper.PreferenceSavedPlaceMapper;
import com.soomgil.preference.infrastructure.persistence.mapper.PreferenceUserPreferenceMapper;
import com.soomgil.user.application.UserSettingsService;
import com.soomgil.user.application.command.UpdateMySettingsCommand;
import com.soomgil.user.domain.model.UserSettingsRecord;
import com.soomgil.user.infrastructure.persistence.UserMeSettingsMapper;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import com.soomgil.user.application.TravelCompanionService;
import com.soomgil.user.infrastructure.persistence.UserMeMapper;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;

class MyPageCacheAspectTest {
    StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked") ValueOperations<String,String> values = mock(ValueOperations.class);
    Map<String,String> entries = new HashMap<>();
    Queries target;
    Queries proxy;

    @BeforeEach void setup() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.get(anyString())).thenAnswer(call -> entries.get(call.getArgument(0)));
        doAnswer(call -> { entries.put(call.getArgument(0),call.getArgument(1)); return null; })
            .when(values).set(anyString(),anyString(),any(Duration.class));
        doAnswer(call -> { entries.put(call.getArgument(0),call.getArgument(1)); return null; })
            .when(values).set(anyString(),anyString());
        target = new Queries();
        AspectJProxyFactory factory = new AspectJProxyFactory(target);
        factory.addAspect(new MyPageCacheAspect(redis,new ObjectMapper().findAndRegisterModules(),120));
        proxy = factory.getProxy();
        login(UUID.randomUUID());
    }
    void login(UUID userId) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(new CurrentUser(userId,null),null,java.util.List.of()));
    }
    @AfterEach void cleanup() {
        SecurityContextHolder.clearContext();
        if(TransactionSynchronizationManager.isSynchronizationActive()) TransactionSynchronizationManager.clearSynchronization();
    }
    @Test void cachesQueriesAndSeparatesUsersAndArguments() {
        assertThat(proxy.load(0).value()).isEqualTo(1);
        assertThat(proxy.load(0).value()).isEqualTo(1);
        assertThat(proxy.load(1).value()).isEqualTo(2);
        login(UUID.randomUUID());
        assertThat(proxy.load(0).value()).isEqualTo(3);
        verify(values,atLeastOnce()).set(anyString(),anyString(),eq(Duration.ofSeconds(120)));
    }
    @Test void reloadsAfterSuccessfulMutation() {
        proxy.load(0); proxy.change();
        assertThat(proxy.load(0).value()).isEqualTo(2);
    }
    @Test void invalidatesOnlyAfterCommitAndDoesNotInvalidateOnRollback() {
        proxy.load(0);
        TransactionSynchronizationManager.initSynchronization();
        proxy.change();
        assertThat(proxy.load(0).value()).isEqualTo(1);
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
        TransactionSynchronizationManager.clearSynchronization();
        assertThat(proxy.load(0).value()).isEqualTo(2);
        TransactionSynchronizationManager.initSynchronization();
        proxy.change();
        TransactionSynchronizationManager.clearSynchronization();
        assertThat(proxy.load(0).value()).isEqualTo(2);
    }
    @Test void resetPhotoInvalidatesProfileAndRelatedViewsOnlyAfterCommit() {
        UUID userId = UUID.randomUUID();
        login(userId);
        var profiles = mock(UserMeMapper.class);
        when(profiles.resetPhoto(userId)).thenReturn(1);
        var factory = new AspectJProxyFactory(new TravelCompanionService(profiles));
        factory.addAspect(new MyPageCacheAspect(redis, new ObjectMapper(), 120));
        TravelCompanionService service = factory.getProxy();

        assertThat(proxy.load(0).value()).isEqualTo(1);
        TransactionSynchronizationManager.initSynchronization();
        service.resetPhoto(userId);
        assertThat(proxy.load(0).value()).isEqualTo(1);
        TransactionSynchronizationManager.getSynchronizations().forEach(s -> s.afterCommit());
        TransactionSynchronizationManager.clearSynchronization();

        assertThat(proxy.load(0).value()).isEqualTo(2);
        assertThat(entries).containsKeys("soomgil:mypage:v1:social:generation", "soomgil:mypage:v1:stories:generation");
    }
    private <T> T cachedService(T service) {
        var factory = new AspectJProxyFactory(service);
        factory.addAspect(new MyPageCacheAspect(redis, new ObjectMapper().findAndRegisterModules(), 120));
        return factory.getProxy();
    }

    @SuppressWarnings("unchecked")
    private ObjectProvider<CurrentUserProvider> currentUserProvider() {
        ObjectProvider<CurrentUserProvider> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(() ->
            (CurrentUser) SecurityContextHolder.getContext().getAuthentication().getPrincipal());
        return provider;
    }

    @Test void savedPlacesCacheSeparatesPagesAndReloadsAfterUnsave() {
        UUID id = UUID.randomUUID();
        login(id);
        var mapper = mock(PreferenceSavedPlaceMapper.class);
        var service = cachedService(new SavedPlaceService(currentUserProvider(), mapper, mock(TourismPlaceFeedClient.class)));
        when(mapper.softDeleteSavedPlace(id.toString(), "KTO", "126508")).thenReturn(1);

        assertThat(service.list(0, 5)).isEqualTo(service.list(0, 5));
        service.list(1, 5);
        verify(mapper).listSavedPlaces(id.toString(), 5, 0);
        verify(mapper).listSavedPlaces(id.toString(), 5, 5);
        service.unsave(new UnsavePlaceCommand(PlaceProvider.KTO, "126508"));
        service.list(0, 5);
        verify(mapper, times(2)).listSavedPlaces(id.toString(), 5, 0);
    }

    @Test void preferencesCacheSeparatesUsersAndDoesNotCachePublicLookups() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        var mapper = mock(PreferenceUserPreferenceMapper.class);
        var service = cachedService(new PreferenceQueryService(currentUserProvider(), mapper));
        login(first);
        assertThat(service.listMyPreferences()).isEqualTo(service.listMyPreferences());
        verify(mapper).hasAnyReaction(first.toString());
        login(second);
        service.listMyPreferences();
        verify(mapper).hasAnyReaction(second.toString());
        service.listPreferences(first);
        service.listPreferences(first);
        verify(mapper, times(3)).hasAnyReaction(first.toString());
    }

    @Test void settingsReadAfterUpdateReturnsFreshValue() {
        UUID id = UUID.randomUUID();
        login(id);
        var mapper = mock(UserMeSettingsMapper.class);
        var service = cachedService(new UserSettingsService(mapper));
        var before = new UserSettingsRecord(id, "ko", "Asia/Seoul", false, null, null, true);
        var after = new UserSettingsRecord(id, "ko", "Asia/Seoul", false, null, null, false);
        when(mapper.findByUserId(id)).thenReturn(Optional.of(before)).thenReturn(Optional.of(before))
            .thenReturn(Optional.of(after));
        when(mapper.updateRecord(id, after)).thenReturn(1);

        assertThat(service.getMySettings(id).tripInviteEmailOptIn()).isTrue();
        assertThat(service.getMySettings(id).tripInviteEmailOptIn()).isTrue();
        verify(mapper).findByUserId(id);
        service.updateMySettings(new UpdateMySettingsCommand(id, null, null, null, false));
        assertThat(service.getMySettings(id).tripInviteEmailOptIn()).isFalse();
        verify(mapper).updateRecord(id, after);
    }

    @Test void fallsBackWhenRedisIsUnavailable() {
        when(values.get(anyString())).thenThrow(new IllegalStateException("unavailable"));
        assertThat(proxy.load(0).value()).isEqualTo(1);
        assertThat(proxy.load(0).value()).isEqualTo(2);
    }
    @Test void corruptCacheDoesNotBreakRead() {
        proxy.load(0);
        entries.replaceAll((key,value) -> key.endsWith(":generation") ? value : "broken json");
        assertThat(proxy.load(0).value()).isEqualTo(2);
    }
    @Test void failedMutationsDoNotInvalidate() {
        proxy.load(0);
        assertThatThrownBy(() -> proxy.fail()).isInstanceOf(IllegalArgumentException.class);
        assertThat(proxy.load(0).value()).isEqualTo(1);
    }
    @Test void unauthenticatedCallsNeverUseCache() {
        SecurityContextHolder.clearContext();
        proxy.load(0); proxy.load(0);
        assertThat(entries).isEmpty();
        assertThat(target.calls).isEqualTo(2);
    }
    @Test void inFlightOldReadCannotRepopulateNewGeneration() {
        target.onLoad = () -> proxy.change();
        assertThat(proxy.load(0).value()).isEqualTo(1);
        target.onLoad = null;
        assertThat(proxy.load(0).value()).isEqualTo(2);
    }
    @Test void writeFailureStillReturnsDatabaseResult() {
        doThrow(new IllegalStateException("unavailable")).when(values).set(anyString(),anyString(),any(Duration.class));
        assertThat(proxy.load(0).value()).isEqualTo(1);
    }
    @Test void resolvesConcreteReturnTypeBehindGenericHandlerInterface() {
        var factory = new AspectJProxyFactory(new GenericQueries());
        factory.addAspect(new MyPageCacheAspect(redis,new ObjectMapper(),120));
        GenericQuery<Result> handler = factory.getProxy();
        assertThat(handler.handle(0)).isEqualTo(new Result(1));
        assertThat(handler.handle(0)).isEqualTo(new Result(1));
    }
    public interface GenericQuery<T> { T handle(int page); }
    public static class GenericQueries implements GenericQuery<Result> {
        int calls;
        @MyPageCached("profile") public Result handle(int page) { return new Result(++calls); }
    }
    public record Result(int value) {}
    public static class Queries {
        int calls;
        Runnable onLoad;
        @MyPageCached("profile") public Result load(int page) { if(onLoad != null) onLoad.run(); return new Result(++calls); }
        @InvalidatesMyPageCache({"profile"}) public void change() {}
        @InvalidatesMyPageCache({"profile"}) public void fail() { throw new IllegalArgumentException(); }
    }
}
