package com.petcare.service;

import com.petcare.dto.PetSitterDto.*;
import com.petcare.entity.Pet;
import com.petcare.entity.PetSitter;
import com.petcare.entity.PetSitterRequest;
import com.petcare.entity.PetSitterRequest.ServiceType;
import com.petcare.entity.PetSitterRequest.Status;
import com.petcare.entity.User;
import com.petcare.repository.PetSitterRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class PetSitterServiceTest {
    private PetSitterRepository repository;
    private PetSitterService service;
    private User owner, provider;
    private PetSitter sitter;
    private Pet pet;
    private LocalDate start, end;
    private static final BigDecimal PRICE = new BigDecimal("300.00");

    @BeforeEach
    void setup() {
        repository = mock(PetSitterRepository.class);
        service = new PetSitterService(repository);
        owner = user(1L, "İpek"); provider = user(2L, "Işık");
        sitter = spy(new PetSitter(provider));
        doReturn(10L).when(sitter).getId();
        sitter.updateProfile("İstanbul", "Kadıköy", "Hayvan bakımı", 2, "Kedi,Köpek", PRICE, null, PRICE, PRICE, true);
        pet = spy(new Pet()); pet.setUser(owner); pet.setName("Pamuk"); pet.setType("Kedi");
        doReturn(20L).when(pet).getId();
        start = LocalDate.now(ZoneId.of("Europe/Istanbul")).plusDays(5); end = start.plusDays(2);
        when(repository.findById(10L)).thenReturn(Optional.of(sitter));
        when(repository.lockSitter(sitter)).thenReturn(sitter);
        when(repository.findOwnedPet(20L, 1L)).thenReturn(Optional.of(pet));
    }
    private User user(Long id, String name) {
        User u = mock(User.class);
        when(u.getId()).thenReturn(id); when(u.getFirstName()).thenReturn(name); when(u.getLastName()).thenReturn("Yılmaz");
        return u;
    }
    private CareInput care(String type, BigDecimal price) { return new CareInput(10L, 20L, type, start, end, "Mama ve su", price); }
    private ProfileInput profile(BigDecimal walk, List<String> types) {
        return new ProfileInput("İstanbul", "Kadıköy", "Hayvan bakım deneyimi", 2, types, PRICE, null, null, walk, true);
    }
    private PetSitterRequest request() { return new PetSitterRequest(sitter,owner,pet,ServiceType.HOME,start,end,PRICE,PRICE.multiply(BigDecimal.valueOf(3)),"Mama ve su"); }

    @Test void createsProfileWithSessionOwner() {
        when(repository.lockUser(1L)).thenReturn(Optional.of(owner));
        when(repository.findByUser(1L)).thenReturn(Optional.empty());
        ProfileResponse result = service.saveProfile(1L, profile(null,List.of("Kedi")));
        assertEquals("İpek Yılmaz",result.name()); assertTrue(result.active());
        verify(repository).saveProfile(argThat(p -> p.getUser() == owner));
    }
    @Test void updatesExistingProfileWithoutDuplicate() {
        when(repository.lockUser(2L)).thenReturn(Optional.of(provider));
        when(repository.findByUser(2L)).thenReturn(Optional.of(sitter));
        ProfileResponse result = service.saveProfile(2L,profile(null,List.of("Kedi")));
        assertEquals(10L,result.id()); assertNull(result.walkPrice()); verify(repository,never()).saveProfile(any());
    }
    @Test void rejectsWalkingWithoutDogs() {
        assertThrows(IllegalArgumentException.class, () -> service.saveProfile(1L,profile(PRICE,List.of("Kedi"))));
        verify(repository,never()).lockUser(any());
    }
    @Test void rejectsInvalidPrice() {
        assertThrows(IllegalArgumentException.class, () -> service.saveProfile(1L,profile(new BigDecimal("0.001"),List.of("Köpek"))));
    }
    @Test void turkishSearchAndServiceFilter() {
        when(repository.findActiveExcept(1L)).thenReturn(List.of(sitter));
        assertEquals(1,service.search(1L,"ışık","istanbul","KADIKÖY","Kedi","HOME").size());
        assertTrue(service.search(1L,null,null,null,"Kedi","WALK").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> service.search(1L,null,null,null,"Aslan",null));
    }
    @Test void inactiveProfileHiddenFromOthers() {
        sitter.setActive(false);
        assertThrows(NoSuchElementException.class, () -> service.getProfile(1L,10L));
        assertFalse(service.getProfile(2L,10L).active());
    }
    @Test void createsRequestWithServerCalculatedPrice() {
        CareResponse result = service.createRequest(1L,care("HOME",PRICE));
        assertEquals(new BigDecimal("900.00"),result.totalPrice()); assertEquals("PENDING",result.status()); assertFalse(result.incoming());
        verify(repository).saveRequest(any());
    }
    @Test void rejectsAnotherUsersPet() {
        when(repository.findOwnedPet(20L,1L)).thenReturn(Optional.empty());
        assertThrows(NoSuchElementException.class, () -> service.createRequest(1L,care("HOME",PRICE)));
        verify(repository,never()).saveRequest(any());
    }
    @Test void rejectsOwnProfileAndInactiveSitter() {
        assertThrows(IllegalArgumentException.class, () -> service.createRequest(2L,care("HOME",PRICE)));
        sitter.setActive(false);
        assertThrows(NoSuchElementException.class, () -> service.createRequest(1L,care("HOME",PRICE)));
    }
    @Test void rejectsChangedPriceAndOverlap() {
        assertThrows(IllegalStateException.class, () -> service.createRequest(1L,care("HOME",BigDecimal.ONE)));
        when(repository.hasAcceptedOverlap(10L,start,end)).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> service.createRequest(1L,care("HOME",PRICE)));
    }
    @Test void rejectsDuplicatePendingRequest() {
        when(repository.hasPendingDuplicate(10L,20L,ServiceType.HOME,start,end)).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> service.createRequest(1L,care("HOME",PRICE)));
    }
    @Test void onlySitterMayAcceptAndOnlyOnce() {
        PetSitterRequest r = request();
        when(repository.findRequest(30L,1L)).thenReturn(Optional.of(r));
        when(repository.findRequest(30L,2L)).thenReturn(Optional.of(r));
        assertThrows(NoSuchElementException.class, () -> service.decide(1L,30L,new DecisionInput("ACCEPTED",null)));
        CareResponse response = service.decide(2L,30L,new DecisionInput("ACCEPTED","Uygunum"));
        assertTrue(response.incoming()); assertEquals("Uygunum",response.reply()); assertEquals(Status.ACCEPTED,r.getStatus());
        assertThrows(IllegalStateException.class, () -> service.decide(2L,30L,new DecisionInput("REJECTED",null)));
    }
    @Test void acceptChecksOverlapAndOwnerCanCancel() {
        PetSitterRequest r = request();
        when(repository.findRequest(30L,2L)).thenReturn(Optional.of(r));
        when(repository.findRequest(30L,1L)).thenReturn(Optional.of(r));
        when(repository.hasAcceptedOverlap(10L,start,end)).thenReturn(true);
        assertThrows(IllegalStateException.class, () -> service.decide(2L,30L,new DecisionInput("ACCEPTED",null)));
        assertEquals("CANCELLED", service.decide(1L,30L,new DecisionInput("CANCELLED",null)).status());
    }
    @Test void validatesDateAndBillingRules() {
        LocalDate base = LocalDate.of(2026,11,29);
        assertEquals(3,PetSitterService.units(ServiceType.HOME,base,base.plusDays(2),base));
        assertEquals(2,PetSitterService.units(ServiceType.OVERNIGHT,base,base.plusDays(2),base));
        assertEquals(1,PetSitterService.units(ServiceType.WALK,base,base,base));
        assertThrows(IllegalArgumentException.class, () -> PetSitterService.units(ServiceType.WALK,base,base.plusDays(1),base));
        assertThrows(IllegalArgumentException.class, () -> PetSitterService.units(ServiceType.OVERNIGHT,base,base,base));
        assertThrows(IllegalArgumentException.class, () -> PetSitterService.units(ServiceType.HOME,base.minusDays(1),base,base));
    }
}
