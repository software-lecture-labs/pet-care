
document.addEventListener("DOMContentLoaded", async () => {
    const petsGrid = document.getElementById("vaccination-pets-grid");
    const calendarTitle = document.getElementById("vaccination-calendar-title");
    const tableBody = document.getElementById("vaccination-table-body");
    const templateButton = document.getElementById(
        "vaccination-template-btn"
    );
    const filterButtons = document.querySelectorAll(".vaccination-filter");
    const vaccinationChart = document.getElementById("vaccination-chart");
    const vaccinationTotal = document.getElementById("vaccination-total");

    const completedCount = document.getElementById(
        "vaccination-completed-count"
    );

    const upcomingCount = document.getElementById(
        "vaccination-upcoming-count"
    );

    const overdueCount = document.getElementById(
        "vaccination-overdue-count"
    );

    const plannedCount = document.getElementById(
        "vaccination-planned-count"
    );

    let availablePets = [];
    let selectedPet = null;
    let allVaccinations = [];
    let vaccinationSchedule = [];
    let activeFilter = "all";

        const scheduleDialog = document.getElementById(
            "vaccination-schedule-dialog"
        );

        const scheduleDialogClose = document.getElementById(
            "vaccination-schedule-dialog-close"
        );

        const scheduleDialogContent = document.getElementById(
            "vaccination-schedule-dialog-content"
        );

        const scheduleDialogTitle = document.getElementById(
            "vaccination-schedule-dialog-title"
        );

            templateButton.addEventListener("click", () => {
                if (!selectedPet) {
                    alert("Önce bir hayvan seçmelisin.");
                    return;
                }

                scheduleDialogTitle.textContent =
                    `💉 ${selectedPet.name} - Aşı Takvimi`;

                renderVaccinationSchedule();

                scheduleDialog.showModal();
            });

            scheduleDialogClose.addEventListener("click", () => {
                scheduleDialog.close();
            });

    filterButtons.forEach((button) => {
        button.addEventListener("click", () => {
            activeFilter = button.dataset.filter;

            filterButtons.forEach((filterButton) => {
                const isActive = filterButton === button;

                filterButton.classList.toggle("active", isActive);
                filterButton.setAttribute("aria-pressed", String(isActive));
            });
            applyVaccinationFilter();
        });
    });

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
        });
    }

    function updateNextVaccination() {
        const nextCard = document.getElementById("vaccination-next-card");
        nextCard.replaceChildren();

        const today = new Date();
        const todayString = [
            today.getFullYear(),
            String(today.getMonth() + 1).padStart(2, "0"),
            String(today.getDate()).padStart(2, "0")
        ].join("-");

        const nextVaccination = allVaccinations
            .filter((vaccination) =>
                vaccination.status !== "completed" &&
                vaccination.nextDate &&
                vaccination.nextDate >= todayString
            )
            .sort((a, b) => a.nextDate.localeCompare(b.nextDate))[0];

        if (!nextVaccination) {
            const message = document.createElement("p");
            message.className = "vaccination-empty-message";
            message.textContent = "Yaklaşan aşı bilgisi bulunmuyor.";
            nextCard.appendChild(message);
            return;
        }

        const name = document.createElement("strong");
        name.textContent = nextVaccination.name;

        const date = document.createElement("p");
        const [year, month, day] = nextVaccination.nextDate.split("-");
        date.textContent = `📅 ${day}.${month}.${year}`;

        nextCard.append(name, date);
    }

    function updateVaccinationSummary() {
        const today = new Date();
        const todayString = [
            today.getFullYear(),
            String(today.getMonth() + 1).padStart(2, "0"),
            String(today.getDate()).padStart(2, "0")
        ].join("-");

        const counts = {
            completed: 0,
            upcoming: 0,
            overdue: 0,
            planned: 0
        };

        allVaccinations.forEach((vaccination) => {
            if (vaccination.status === "completed") {
                counts.completed++;
            } else if (!vaccination.nextDate) {
                counts.planned++;
            } else if (vaccination.nextDate < todayString) {
                counts.overdue++;
            } else {
                counts.upcoming++;
            }
        });

        vaccinationTotal.textContent = String(allVaccinations.length);
        completedCount.textContent = String(counts.completed);
        upcomingCount.textContent = String(counts.upcoming);
        overdueCount.textContent = String(counts.overdue);
        plannedCount.textContent = String(counts.planned);

        const total = allVaccinations.length;

        if (total === 0) {
            vaccinationChart.style.background =
                "conic-gradient(#e9e2f2 0% 100%)";
            vaccinationChart.setAttribute(
                "aria-label",
                "Henüz aşı kaydı bulunmuyor"
            );
            return;
        }

        const colors = {
            completed: "#79c69b",
            upcoming: "#f6c36b",
            overdue: "#ed7e9e",
            planned: "#b494e9"
        };

        let currentPercentage = 0;
        const segments = [];

        Object.entries(counts).forEach(([status, count]) => {
            if (count === 0) return;

            const nextPercentage = currentPercentage + (count / total) * 100;

            segments.push(
                `${colors[status]} ${currentPercentage}% ${nextPercentage}%`
            );

            currentPercentage = nextPercentage;
        });

        vaccinationChart.style.background =
            `conic-gradient(${segments.join(", ")})`;

        vaccinationChart.setAttribute(
            "aria-label",
            `Toplam ${total} aşı: ${counts.completed} tamamlandı, ` +
            `${counts.upcoming} yaklaşıyor, ${counts.overdue} gecikti, ` +
            `${counts.planned} planlanmadı`
        );

    }

    function applyVaccinationFilter() {
        const today = new Date().toLocaleDateString("en-CA");

        const filteredVaccinations = allVaccinations.filter((vaccination) => {
            const isCompleted = vaccination.status === "completed";
            const nextDate = vaccination.nextDate;

            switch (activeFilter) {
                case "completed":
                    return isCompleted;

                case "upcoming":
                    return !isCompleted && nextDate && nextDate >= today;

                case "overdue":
                    return !isCompleted && nextDate && nextDate < today;

                default:
                    return true;
            }
        });

        if (filteredVaccinations.length === 0) {
            tableBody.replaceChildren();

            const row = document.createElement("tr");
            const cell = document.createElement("td");

            cell.colSpan = 5;
            cell.className = "vaccination-table-empty";
            cell.textContent = "Bu filtreye uygun aşı kaydı bulunmuyor.";

            row.appendChild(cell);
            tableBody.appendChild(row);
            return;
        }
        renderVaccinations(filteredVaccinations);
    }

    // Aşı kayıtlarını güvenli DOM metotlarıyla tabloya yerleştir.
    function renderVaccinations(vaccinations) {
        tableBody.replaceChildren();

        const formatDate = (value) => {
            if (!value) return "—";

            const parts = value.split("-");
            if (parts.length !== 3) return "—";

            return `${parts[2]}.${parts[1]}.${parts[0]}`;
        };

        const statusLabels = {
            planned: "Planlandı",
            completed: "Tamamlandı"
        };

        vaccinations.forEach((vaccination) => {
            const row = document.createElement("tr");

            function addCell(value) {
                const cell = document.createElement("td");
                cell.textContent = value;
                row.appendChild(cell);
                return cell;
            }

            const nameCell = addCell("");
            const nameWrapper = document.createElement("div");
            nameWrapper.className = "vaccination-name-cell";

            const icon = document.createElement("span");
            icon.className = "vaccination-name-icon";
            icon.textContent = "💉";

            const name = document.createElement("span");
            name.textContent = vaccination.name || "İsimsiz Aşı";

            nameWrapper.append(icon, name);
            nameCell.appendChild(nameWrapper);

            addCell(formatDate(vaccination.lastDate));
            addCell(formatDate(vaccination.nextDate));

            const statusCell = addCell("");
            const status = document.createElement("span");

            const statusValue =
                vaccination.status === "completed"
                    ? "completed"
                    : "planned";

            status.className = `vaccination-status ${statusValue}`;
            status.textContent = statusLabels[statusValue];
            statusCell.appendChild(status);

            addCell(vaccination.description?.trim() || "—");
            tableBody.appendChild(row);
        });
    }

    function renderVaccinationSchedule() {
        const container = document.getElementById(
            "vaccination-schedule-dialog-content"
        );

        if (!container) return;

        container.replaceChildren();

        if (vaccinationSchedule.length === 0) {
            const message = document.createElement("p");
            message.textContent =
                "Bu hayvan için henüz aşı takvimi değerlendirmesi bulunmuyor.";

            container.appendChild(message);
            return;
        }

        vaccinationSchedule.forEach((schedule) => {
            const card = document.createElement("div");
            card.className = "vaccination-schedule-card";

            const title = document.createElement("h4");
            title.textContent =
                `💉 ${schedule.vaccineName || "Aşı"}`;

            const petName = document.createElement("p");
            petName.textContent =
                `🐾 Hayvan: ${schedule.petName || "Bilinmiyor"}`;

            const lastDate = document.createElement("p");

            lastDate.textContent = schedule.lastDate
                ? `📅 Son uygulama: ${schedule.lastDate
                    .split("-").reverse().join(".")}`
                : "📅 Son uygulama tarihi bilinmiyor";

            const explanation = document.createElement("p");
            explanation.textContent =
                schedule.explanation || "Değerlendirme bulunmuyor.";

            const review = document.createElement("p");
            review.className = "vaccination-schedule-review";

            review.textContent = schedule.veterinarianReviewRequired
                ? "⚠️ Veteriner değerlendirmesi gerekli"
                : "✅ Ek veteriner değerlendirmesi işaretlenmemiş";

            card.append(
                title,
                petName,
                lastDate,
                explanation,
                review
            );

            container.appendChild(card);
        });
    }

    // Seçilen hayvanın aşı kayıtlarını API'den yükle.
    async function updateSelectedPet() {
        allVaccinations = [];
        updateVaccinationSummary();
        updateNextVaccination();
        vaccinationSchedule = [];
        calendarTitle.textContent = selectedPet
            ? `${selectedPet.name} - Aşı Takvimi`
            : "Aşı Takvimi";

        // Tabloya güvenli şekilde bilgi mesajı ekle.
        function showTableMessage(message) {
            tableBody.replaceChildren();

            const row = document.createElement("tr");
            const cell = document.createElement("td");

            cell.colSpan = 5;
            cell.className = "vaccination-table-empty";
            cell.textContent = message;

            row.appendChild(cell);
            tableBody.appendChild(row);
        }

        if (!selectedPet) {
            showTableMessage("Aşı kayıtlarını görmek için bir hayvan seç.");
            return;
        }

        const petId = selectedPet.id;

        showTableMessage("Aşı kayıtları yükleniyor...");

        try {
            const response = await fetch(
                `api/vaccinations?petId=${encodeURIComponent(petId)}`,
                { credentials: "same-origin" }
            );

            if (!response.ok) {
                throw new Error("Aşı kayıtları yüklenemedi.");
            }

            const vaccinations = await response.json();

            if (!Array.isArray(vaccinations)) {
                throw new Error("Beklenmeyen API yanıtı.");
            }

            if (selectedPet?.id !== petId) {
                return;
            }
            allVaccinations = vaccinations;

            const scheduleResponse = await fetch(
                `api/vaccinations/schedule?petId=${encodeURIComponent(petId)}`,
                { credentials: "same-origin" }
            );

            if (!scheduleResponse.ok) {
                throw new Error("Aşı takvimi değerlendirmeleri yüklenemedi.");
            }

            const scheduleData = await scheduleResponse.json();

            if (!Array.isArray(scheduleData)) {
                throw new Error("Beklenmeyen aşı takvimi API yanıtı.");
            }

        // Kullanıcı istek sırasında başka hayvan seçmiş olabilir.
            if (selectedPet?.id !== petId) {
                return;
            }

            vaccinationSchedule = scheduleData;
            renderVaccinationSchedule();

            updateVaccinationSummary();
            updateNextVaccination();
            // Kullanıcı istek sırasında başka hayvan seçmiş olabilir.
            if (selectedPet?.id !== petId) {
                return;
            }

            if (vaccinations.length === 0) {
                showTableMessage(
                    "Bu hayvan için henüz aşı kaydı bulunmuyor."
                );
                return;
            }

            applyVaccinationFilter();

        } catch (error) {
            console.error("Aşı kayıtları yüklenirken hata:", error);

            if (selectedPet?.id === petId) {
                showTableMessage(error.message);
            }
        }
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
