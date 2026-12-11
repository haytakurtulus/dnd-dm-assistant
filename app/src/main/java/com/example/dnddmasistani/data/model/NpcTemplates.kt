package com.example.dnddmasistani.data.model

/**
 * Hazır NPC / yaratık şablonları. DM "NPC Ekle"de listeden seçince ad, can ve AC kendiliğinden dolar.
 *
 * KAYNAK VE LİSANS: Değerler (can, AC, hız, zorluk derecesi) Wizards of the Coast'un
 * "System Reference Document 5.1" (SRD 5.1) belgesinden alınmıştır; SRD 5.1, Creative Commons
 * Attribution 4.0 (CC BY 4.0) lisansıyla yayımlanmıştır: https://creativecommons.org/licenses/by/4.0/
 * Türkçe adlar bizim çevirimizdir. Resmi D&D görselleri KULLANILMAZ (telifli); token görselleri
 * isteğe bağlı olarak kendi ürettiğimiz `assets/npc/<id>.png` dosyalarından gelir.
 */
data class NpcTemplate(
    /** Görsel dosya adı ve kimlik (ör. "goblin" → assets/npc/goblin.png). */
    val id: String,
    val name: String,
    val hp: Int,
    val ac: Int,
    /** Hız (fit). NPC'lerde hareket sınırı uygulanmaz, DM'e bilgi olarak gösterilir. */
    val speedFeet: Int,
    /** Zorluk derecesi (Challenge Rating). */
    val cr: String
)

object NpcTemplates {
    val all: List<NpcTemplate> = listOf(
        NpcTemplate("koylu", "Köylü", 4, 10, 30, "0"),
        NpcTemplate("kobold", "Kobold", 5, 12, 30, "1/8"),
        NpcTemplate("dev_sican", "Dev Sıçan", 7, 12, 30, "1/8"),
        NpcTemplate("haydut", "Haydut", 11, 12, 30, "1/8"),
        NpcTemplate("muhafiz", "Muhafız", 11, 16, 30, "1/8"),
        NpcTemplate("tarikatci", "Tarikatçı", 9, 12, 30, "1/8"),
        NpcTemplate("goblin", "Goblin", 7, 15, 30, "1/4"),
        NpcTemplate("kurt", "Kurt", 11, 13, 40, "1/4"),
        NpcTemplate("iskelet", "İskelet", 13, 13, 30, "1/4"),
        NpcTemplate("zombi", "Zombi", 22, 8, 20, "1/4"),
        NpcTemplate("ork", "Ork", 15, 13, 30, "1/2"),
        NpcTemplate("hobgoblin", "Hobgoblin", 11, 18, 30, "1/2"),
        NpcTemplate("gnoll", "Gnoll", 22, 15, 30, "1/2"),
        NpcTemplate("kabadayi", "Kabadayı", 32, 11, 30, "1/2"),
        NpcTemplate("bugbear", "Bugbear", 27, 16, 30, "1"),
        NpcTemplate("dev_orumcek", "Dev Örümcek", 26, 14, 30, "1"),
        NpcTemplate("gulyabani", "Gulyabani", 22, 12, 30, "1"),
        NpcTemplate("dev_kurt", "Dev Kurt", 37, 14, 50, "1"),
        NpcTemplate("boz_ayi", "Boz Ayı", 34, 11, 40, "1"),
        NpcTemplate("haydut_reisi", "Haydut Reisi", 65, 15, 30, "2"),
        NpcTemplate("ogre", "Ogre", 59, 11, 40, "2"),
        NpcTemplate("kara_ejder_yavrusu", "Kara Ejder Yavrusu", 33, 17, 30, "2"),
        NpcTemplate("baykusayi", "Baykuşayı", 59, 13, 40, "3")
    )

    fun byId(id: String?): NpcTemplate? = all.firstOrNull { it.id == id }

    /** Kaynak gösterimi (yardım ekranı ve rapor). */
    const val ATTRIBUTION =
        "Yaratık değerleri, Wizards of the Coast LLC'nin System Reference Document 5.1 (SRD 5.1) belgesinden " +
            "alınmıştır. SRD 5.1, Creative Commons Attribution 4.0 International (CC BY 4.0) lisansıyla " +
            "yayımlanmıştır. Türkçe adlar ve uyarlama bu projeye aittir; resmi D&D görselleri kullanılmamıştır."
}
