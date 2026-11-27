
document.addEventListener("DOMContentLoaded", async () => {
    const petsGrid = document.getElementById("vaccination-pets-grid");
    const calendarTitle = document.getElementById("vaccination-calendar-title");
    const tableBody = document.getElementById("vaccination-table-body");
    const formPet = document.getElementById("vaccination-pet");

    let availablePets = [];
    let selectedPet = null;

    // Ortak oturum kontrolünü bekle.
    if (!window.petCareAuthReady) {
        console.error("Ortak oturum kontrolü bulunamadı.");
        return;
    }

    try {
        const user = await window.petCareAuthReady;
        if (!user) return;
    } catch (error) {
        console.error("Aşı Takibi oturum kontrolü hatası:", error);
        return;
    }

    function petEmoji(type) {
        const normalizedType = String(type || "").toLowerCase();

        if (normalizedType.includes("kedi") || normalizedType === "cat") {
            return "🐱";
        }

        if (normalizedType.includes("köpek") || normalizedType === "dog") {
            return "🐶";
        }

        if (normalizedType.includes("kuş") || normalizedType === "bird") {
            return "🐦";
        }

        return "🐾";
    }

    // Hayvan kartlarını güvenli DOM metotlarıyla oluştur.
    function renderPets() {
        petsGrid.replaceChildren();
        formPet.replaceChildren();

        const placeholder = document.createElement("option");
        placeholder.value = "";
        placeholder.textContent = "Hayvan seçiniz";
        formPet.appendChild(placeholder);

        if (availablePets.length === 0) {
            const message = document.createElement("p");
            message.className = "vaccination-empty-message";
            message.textContent =
                "Henüz kayıtlı hayvanın bulunmuyor. Önce Hayvanlarım sayfasından hayvan ekleyebilirsin. 🐾";

            petsGrid.appendChild(message);
            return;
        }

        availablePets.forEach((pet) => {
            const card = document.createElement("button");
            card.type = "button";
            card.className = "vaccination-pet-card";

            const isSelected = selectedPet?.id === pet.id;

            if (isSelected) {
                card.classList.add("active");
            }

            card.setAttribute("aria-pressed", String(isSelected));

            const avatar = document.createElement("div");
            avatar.className = "vaccination-pet-avatar";

            const emoji = document.createElement("span");
            emoji.textContent = petEmoji(pet.type);
            avatar.appendChild(emoji);

            if (pet.photoPath) {
                const image = document.createElement("img");
                image.alt = `${pet.name} profil fotoğrafı`;
                image.src = `api/pet-photos/${encodeURIComponent(pet.id)}`;
                image.loading = "lazy";

                image.addEventListener("load", () => {
                    emoji.hidden = true;
                });

                image.addEventListener("error", () => {
                    image.remove();
                    emoji.hidden = false;
                });

                avatar.appendChild(image);
            }

            const info = document.createElement("div");
            info.className = "vaccination-pet-info";

            const name = document.createElement("h3");
            name.textContent = pet.name || "İsimsiz Hayvan";

            const details = document.createElement("p");
            details.textContent = pet.breed || pet.type || "Evcil hayvan";

            info.append(name, details);
            card.append(avatar, info);

            card.addEventListener("click", () => {
                selectedPet = pet;
                renderPets();
                updateSelectedPet();
            });

            petsGrid.appendChild(card);

            const option = document.createElement("option");
            option.value = String(pet.id);
            option.textContent = pet.name || "İsimsiz Hayvan";
            formPet.appendChild(option);
        });

        if (selectedPet) {
            formPet.value = String(selectedPet.id);
        }
    }

    // Seçilen hayvanın başlığını ve boş kayıt mesajını güncelle.
    function updateSelectedPet() {
        calendarTitle.textContent = selectedPet
            ? `${selectedPet.name} - Aşı Takvimi`
            : "Aşı Takvimi";

        tableBody.replaceChildren();

        const row = document.createElement("tr");
        const cell = document.createElement("td");

        cell.colSpan = 6;
        cell.className = "vaccination-table-empty";
        cell.textContent = selectedPet
            ? "Aşı kayıtları henüz yüklenmedi."
            : "Aşı kayıtlarını görmek için bir hayvan seç.";

        row.appendChild(cell);
        tableBody.appendChild(row);
    }

    // Giriş yapan kullanıcının hayvanlarını getir.
    async function loadPets() {
        try {
            const response = await fetch("api/pets", {
                credentials: "same-origin"
            });

            if (response.status === 401) {
                throw new Error("Hayvanlarını görüntülemek için giriş yapmalısın.");
            }

            if (!response.ok) {
                throw new Error("Hayvanlar yüklenemedi.");
            }

            const data = await response.json();

            if (!Array.isArray(data)) {
                throw new Error("Beklenmeyen API yanıtı.");
            }

            availablePets = data;

            if (availablePets.length > 0) {
                selectedPet = availablePets[0];
            }

            renderPets();
            updateSelectedPet();

        } catch (error) {
            console.error("Hayvanlar yüklenirken hata:", error);

            petsGrid.replaceChildren();

            const message = document.createElement("p");
            message.className = "vaccination-empty-message";
            message.textContent = error.message;

            petsGrid.appendChild(message);
        }
    }

    await loadPets();
});
