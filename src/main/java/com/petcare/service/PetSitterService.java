package com.petcare.service;

import com.petcare.dto.PetSitterDto.*;
import com.petcare.entity.Pet;
import com.petcare.entity.PetSitter;
import com.petcare.entity.PetSitterRequest;
import com.petcare.entity.PetSitterRequest.ServiceType;
import com.petcare.entity.PetSitterRequest.Status;
import com.petcare.entity.User;
import com.petcare.repository.PetSitterRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Stream;

@ApplicationScoped
@Transactional
public class PetSitterService {
    private static final Locale TURKISH = Locale.forLanguageTag("tr-TR");
    private static final ZoneId CARE_ZONE = ZoneId.of("Europe/Istanbul");
    private static final List<String> PET_TYPES = List.of("Kedi", "Köpek", "Kuş", "Diğer");
    private static final BigDecimal MAX_PRICE = new BigDecimal("999999.99");
    private final PetSitterRepository repository;

    protected PetSitterService() { this.repository = null; }
    @Inject
    public PetSitterService(PetSitterRepository repository) { this.repository = repository; }

    // Küçük kullanıcı dizininde Java'nın Türkçe locale'i kullanılır; DB collation'ına bağımlı değildir.
    public List<ProfileResponse> search(Long userId, String name, String city, String district,
                                        String petType, String service) {
        String nameFilter = normalizedFilter(name);
        String cityFilter = normalizedFilter(city);
        String districtFilter = normalizedFilter(district);
        String typeFilter = optionalText(petType, 30);
        if (typeFilter != null && !PET_TYPES.contains(typeFilter)) throw invalid("Geçersiz hayvan türü.");
        ServiceType serviceFilter = optionalText(service, 20) == null ? null : parseService(service.trim());
        return repository.findActiveExcept(userId).stream()
                .filter(s -> lower(s.getUser().getFirstName() + " " + s.getUser().getLastName()).contains(nameFilter))
                .filter(s -> lower(s.getCity()).contains(cityFilter) && lower(s.getDistrict()).contains(districtFilter))
                .filter(s -> typeFilter == null || supports(s, typeFilter))
                .filter(s -> serviceFilter == null || price(s, serviceFilter) != null)
                .filter(s -> serviceFilter != ServiceType.WALK || typeFilter == null || "Köpek".equals(typeFilter))
                .map(ProfileResponse::from).toList();
    }

    public ProfileResponse getProfile(Long userId, Long id) {
        requireId(id);
        PetSitter sitter = repository.findById(id).orElseThrow(() -> missing("Bakıcı bulunamadı."));
        if (!sitter.isActive() && !sitter.getUser().getId().equals(userId)) throw missing("Bakıcı bulunamadı.");
        return ProfileResponse.from(sitter);
    }
    public Optional<ProfileResponse> getOwnProfile(Long userId) {
        return repository.findByUser(userId).map(ProfileResponse::from);
    }

    public ProfileResponse saveProfile(Long userId, ProfileInput input) {
        if (input == null) throw invalid("Profil bilgileri gereklidir.");
        String city = requiredText(input.city(), 100, "İl");
        String district = requiredText(input.district(), 100, "İlçe");
        String bio = requiredText(input.bio(), 1000, "Hakkımda");
        if (input.experienceYears() == null || input.experienceYears() < 0 || input.experienceYears() > 70)
            throw invalid("Deneyim yılı 0 ile 70 arasında olmalıdır.");
        if (input.petTypes() == null || input.petTypes().isEmpty() || input.petTypes().size() > PET_TYPES.size()
                || input.petTypes().stream().anyMatch(t -> t == null || !PET_TYPES.contains(t)))
            throw invalid("En az bir geçerli hayvan türü seçin.");
        List<String> types = PET_TYPES.stream().filter(input.petTypes()::contains).toList();
        BigDecimal home = validPrice(input.homePrice());
        BigDecimal day = validPrice(input.dayPrice());
        BigDecimal overnight = validPrice(input.overnightPrice());
        BigDecimal walk = validPrice(input.walkPrice());
        if (Stream.of(home, day, overnight, walk).allMatch(Objects::isNull))
            throw invalid("En az bir hizmet ve ücret belirleyin.");
        if (walk != null && !types.contains("Köpek")) throw invalid("Yürüyüş hizmeti için Köpek türünü seçin.");
        if (input.active() == null) throw invalid("Profil durumu gereklidir.");
        User user = repository.lockUser(userId).orElseThrow(() -> missing("Kullanıcı bulunamadı."));
        Optional<PetSitter> existing = repository.findByUser(userId);
        PetSitter sitter = existing.map(repository::lockSitter).orElseGet(() -> new PetSitter(user));
        sitter.updateProfile(city, district, bio, input.experienceYears(), String.join(",", types),
                home, day, overnight, walk, input.active());
        if (existing.isEmpty()) repository.saveProfile(sitter);
        return ProfileResponse.from(sitter);
    }

    public ProfileResponse setActive(Long userId, ActiveInput input) {
        if (input == null || input.active() == null) throw invalid("Profil durumu gereklidir.");
        PetSitter sitter = repository.findByUser(userId).map(repository::lockSitter)
                .orElseThrow(() -> missing("Bakıcı profiliniz bulunamadı."));
        sitter.setActive(input.active());
        return ProfileResponse.from(sitter);
    }

    public List<CareResponse> getRequests(Long userId) {
        return repository.findRequests(userId).stream().map(r -> CareResponse.from(r, userId)).toList();
    }

    public CareResponse createRequest(Long userId, CareInput input) {
        if (input == null) throw invalid("Talep bilgileri gereklidir.");
        requireId(input.sitterId());
        requireId(input.petId());
        ServiceType service = parseService(input.serviceType());
        LocalDate start = input.startDate();
        LocalDate end = input.endDate();
        long units = units(service, start, end, today());
        String message = requiredText(input.message(), 1000, "Mesaj");
        PetSitter sitter = repository.findById(input.sitterId()).map(repository::lockSitter)
                .orElseThrow(() -> missing("Bakıcı bulunamadı."));
        if (!sitter.isActive()) throw missing("Bakıcı şu anda hizmet vermiyor.");
        if (sitter.getUser().getId().equals(userId)) throw invalid("Kendinize bakım talebi gönderemezsiniz.");
        Pet pet = repository.findOwnedPet(input.petId(), userId)
                .orElseThrow(() -> missing("Hayvan bulunamadı."));
        if (!supports(sitter, pet.getType()) || (service == ServiceType.WALK && !"Köpek".equals(pet.getType())))
            throw invalid("Seçilen hayvan türü bu hizmet için uygun değil.");
        BigDecimal fee = price(sitter, service);
        if (fee == null) throw invalid("Bakıcı bu hizmeti sunmuyor.");
        if (input.expectedUnitPrice() == null || fee.compareTo(input.expectedUnitPrice()) != 0)
            throw conflict("Hizmet ücreti değişmiş. Bakıcı detaylarını yeniden açın.");
        if (repository.hasAcceptedOverlap(sitter.getId(), start, end))
            throw conflict("Bakıcı seçilen tarihlerde başka bir talebi kabul etmiş.");
        if (repository.hasPendingDuplicate(sitter.getId(), pet.getId(), service, start, end))
            throw conflict("Bu bakım talebi zaten gönderilmiş.");
        PetSitterRequest request = new PetSitterRequest(sitter, pet.getUser(), pet, service, start, end,
                fee, fee.multiply(BigDecimal.valueOf(units)), message);
        repository.saveRequest(request);
        return CareResponse.from(request, userId);
    }

    public CareResponse decide(Long userId, Long id, DecisionInput input) {
        requireId(id);
        if (input == null || input.status() == null) throw invalid("Talep durumu gereklidir.");
        Status target;
        try { target = Status.valueOf(input.status()); }
        catch (IllegalArgumentException e) { throw invalid("Geçersiz talep durumu."); }
        if (target == Status.PENDING) throw invalid("Talep beklemeye alınamaz.");
        PetSitterRequest request = repository.findRequest(id, userId)
                .orElseThrow(() -> missing("Bakım talebi bulunamadı."));
        PetSitter sitter = repository.lockSitter(request.getSitter());
        repository.refreshRequest(request);
        boolean incoming = sitter.getUser().getId().equals(userId);
        if (target == Status.CANCELLED) {
            if (incoming || !request.getOwner().getId().equals(userId)) throw missing("Bakım talebi bulunamadı.");
            if (request.getStatus() != Status.PENDING && request.getStatus() != Status.ACCEPTED)
                throw conflict("Bu talep artık iptal edilemez.");
            if (request.getStatus() == Status.ACCEPTED && request.getStartDate().isBefore(today()))
                throw conflict("Başlamış bakım talebi iptal edilemez.");
            request.cancel();
        } else {
            if (!incoming) throw missing("Bakım talebi bulunamadı.");
            if (request.getStatus() != Status.PENDING) throw conflict("Bu talep daha önce yanıtlanmış.");
            String reply = optionalText(input.reply(), 1000);
            if (target == Status.ACCEPTED) {
                if (request.getPet() == null) throw conflict("Talepteki hayvan artık mevcut değil.");
                if (request.getStartDate().isBefore(today())) throw conflict("Geçmiş tarihli talep kabul edilemez.");
                if (repository.hasAcceptedOverlap(sitter.getId(), request.getStartDate(), request.getEndDate()))
                    throw conflict("Bu tarihlerde kabul edilmiş başka bir bakım talebi var.");
            }
            // Pasif profil yeni talep almaz; daha önce gelen talepleri yönetebilir.
            request.decide(target, reply);
        }
        return CareResponse.from(request, userId);
    }

    private static LocalDate today() { return LocalDate.now(CARE_ZONE); }
    static long units(ServiceType type, LocalDate start, LocalDate end, LocalDate today) {
        if (start == null || end == null || start.isBefore(today) || end.isBefore(start))
            throw invalid("Geçerli başlangıç ve bitiş tarihleri seçin.");
        if (start.isAfter(today.plusYears(1))) throw invalid("En fazla bir yıl ilerisi için talep oluşturabilirsiniz.");
        long days = ChronoUnit.DAYS.between(start, end);
        if (days > 29) throw invalid("Bir talep en fazla 30 takvim günü olabilir.");
        if (type == ServiceType.WALK && days != 0) throw invalid("Yürüyüş talebi tek günlük olmalıdır.");
        if (type == ServiceType.OVERNIGHT && days == 0) throw invalid("Konaklama için en az bir gece seçin.");
        return type == ServiceType.OVERNIGHT ? days : days + 1;
    }
    private static boolean supports(PetSitter s, String type) { return List.of(s.getPetTypes().split(",")).contains(type); }
    private static BigDecimal price(PetSitter s, ServiceType type) {
        return switch (type) {
            case HOME -> s.getHomePrice(); case DAY -> s.getDayPrice();
            case OVERNIGHT -> s.getOvernightPrice(); case WALK -> s.getWalkPrice();
        };
    }
    private static ServiceType parseService(String value) {
        if (value == null) throw invalid("Hizmet seçin.");
        try { return ServiceType.valueOf(value); }
        catch (IllegalArgumentException e) { throw invalid("Geçersiz hizmet türü."); }
    }
    private static BigDecimal validPrice(BigDecimal price) {
        if (price == null) return null;
        if (price.signum() <= 0 || price.compareTo(MAX_PRICE) > 0 || price.stripTrailingZeros().scale() > 2)
            throw invalid("Ücret 0,01 ile 999.999,99 TL arasında ve en fazla iki ondalık basamaklı olmalıdır.");
        return price.setScale(2, RoundingMode.UNNECESSARY);
    }
    private static String requiredText(String value, int max, String field) {
        String cleaned = optionalText(value, max);
        if (cleaned == null) throw invalid(field + " gereklidir.");
        return cleaned;
    }
    private static String optionalText(String value, int max) {
        if (value == null || value.isBlank()) return null;
        String cleaned = value.strip();
        if (cleaned.length() > max || cleaned.indexOf('\0') >= 0) throw invalid("Metin geçersiz veya çok uzun.");
        return cleaned;
    }
    private static String normalizedFilter(String value) { return lower(Objects.requireNonNullElse(optionalText(value, 150), "")); }
    private static String lower(String value) { return value.toLowerCase(TURKISH); }
    private static void requireId(Long id) { if (id == null || id <= 0) throw invalid("Geçersiz ID."); }
    private static IllegalArgumentException invalid(String message) { return new IllegalArgumentException(message); }
    private static SitterNotFoundException missing(String message) { return new SitterNotFoundException(message); }
    private static SitterConflictException conflict(String message) { return new SitterConflictException(message); }

    // Beklenen iş kuralı hataları; beklenmeyen sunucu hataları 404/409 olarak gizlenmez.
    public static class SitterNotFoundException extends NoSuchElementException {
        public SitterNotFoundException(String message) { super(message); }
    }
    public static class SitterConflictException extends IllegalStateException {
        public SitterConflictException(String message) { super(message); }
    }
}
