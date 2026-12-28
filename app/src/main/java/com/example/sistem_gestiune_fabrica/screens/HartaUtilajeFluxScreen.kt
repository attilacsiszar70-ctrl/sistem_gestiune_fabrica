package com.example.sistem_gestiune_fabrica.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

data class ConexiuneFlux(
    val id: String = "",
    val fromUtilajId: String = "",
    val toUtilajId: String = "",
    val fazaNume: String = "",
    val reperId: String = "",
    val descriere: String = ""
)

data class StatisticaUtilaj(
    val realizatBuc: Int = 0,
    val tintaBuc: Int = 0,
    val procentProductie: Float = 0f,
    val timpNecesarOre: Float = 0f, // ore necesare pentru producerea țintei
    val capacitateDisponibilaOre: Float = 8f, // ore disponibile pe zi (nrSchimburi * 8h)
    val procentAcoperire: Float = 0f // (timpNecesarOre / capacitateDisponibilaOre) * 100%
)

data class UtilajModel(
    val id: String = "",
    val nume: String = "",
    val cod: String = "",
    val descriere: String = "", // text liber, afișat pe card
    val posX: Float = 100f,
    val posY: Float = 100f,
    val latime: Float = 180f,
    val inaltime: Float = 150f,
    val fazeAsociate: List<String> = emptyList(), // Faze pe care le execută acest utilaj
    val pieseAsociate: List<String> = emptyList(), // ID-uri de repere atașate direct acestui utilaj
    val durateOperareSecunde: Map<String, Int> = emptyMap(), // cheie (piesa sau faza) -> secunde/bucata
    val fazePiese: Map<String, List<FazaPiesa>> = emptyMap(), // piesa -> fazele ei pe acest utilaj
    val numarSchimburi: Int = 1, // 1, 2 sau 3 schimburi (8 ore / schimb)
    val orePerSchimb: Float = 8f, // implicit 8h / schimb
    val imagineBase64: String = "", // Poza utilajului comprimată
    val atelier: String = "Atelier0",
    val culoareHex: Long = 0xFF00838FL,
    val mentenantaResetTimestamp: Long = 0L, // 0 = contorul nu a fost resetat niciodată
    val mentenantaIntervalOre: Float = 0f, // 0 = fără limită de avertizare
    val checklistMentenanta: List<String> = CHECKLIST_EXEMPLU,
    val checklistBifate: List<String> = emptyList(), // bifele de la ultima resetare
    val scule: List<SculaModel> = emptyList(),
    val pieseAltAtelier: Set<String> = emptySet() // calculat din rețete, nu se salvează: vezi cuPieseDinAlteAteliere
)

/** Utilajul salvat în harta_utilaje. */
fun citesteUtilaj(id: String, data: Map<String, Any?>): UtilajModel =
    UtilajModel(
        id = id,
        nume = data["nume"]?.toString() ?: "Utilaj",
        cod = data["cod"]?.toString() ?: id,
        descriere = data["descriere"]?.toString() ?: "",
        posX = (data["posX"] as? Number)?.toFloat() ?: 100f,
        posY = (data["posY"] as? Number)?.toFloat() ?: 100f,
        latime = (data["latime"] as? Number)?.toFloat() ?: 180f,
        inaltime = (data["inaltime"] as? Number)?.toFloat() ?: 145f,
        fazeAsociate = (data["fazeAsociate"] as? List<*>)?.map { it.toString() } ?: emptyList(),
        pieseAsociate = (data["pieseAsociate"] as? List<*>)?.map { it.toString() } ?: emptyList(),
        durateOperareSecunde = ((data["durateOperareSecunde"] as? Map<*, *>) ?: emptyMap<Any, Any>())
            .mapNotNull { (k, v) ->
                val kStr = k?.toString() ?: return@mapNotNull null
                val vInt = (v as? Number)?.toInt() ?: return@mapNotNull null
                kStr to vInt
            }.toMap(),
        fazePiese = citesteFazePiese(data["fazePiese"]),
        numarSchimburi = (data["numarSchimburi"] as? Number)?.toInt() ?: 1,
        orePerSchimb = (data["orePerSchimb"] as? Number)?.toFloat() ?: 8f,
        imagineBase64 = data["imagineBase64"]?.toString() ?: "",
        atelier = data["atelier"]?.toString() ?: "Atelier0",
        culoareHex = (data["culoareHex"] as? Number)?.toLong() ?: 0xFF00838FL,
        mentenantaResetTimestamp = (data["mentenantaResetTimestamp"] as? Number)?.toLong() ?: 0L,
        mentenantaIntervalOre = (data["mentenantaIntervalOre"] as? Number)?.toFloat() ?: 0f,
        checklistMentenanta = citesteChecklist(data["checklistMentenanta"]),
        checklistBifate = (data["checklistBifate"] as? List<*>)?.map { it.toString() } ?: emptyList(),
        scule = citesteScule(data["scule"])
    )

data class AtelierModel(
    val id: String = "",
    val nume: String = "",
    val posX: Float = 50f,
    val posY: Float = 50f,
    val latime: Float = 400f,
    val inaltime: Float = 300f,
    val culoareHex: Long = 0xFFE0F2F1L
)

// Helper pentru decodare Bitmap din Base64
fun decodeBase64ToBitmap(base64Str: String): Bitmap? {
    if (base64Str.isBlank()) return null
    return try {
        val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
    } catch (_: Exception) {
        null
    }
}

// Helper pentru comprimare Uri în Base64 la o rezoluție optimizată pentru Firestore (~200px)
fun comprimaImagineInBase64(context: android.content.Context, uri: Uri): String {
    return try {
        val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
        val originalBitmap = BitmapFactory.decodeStream(inputStream)
        inputStream?.close()
        if (originalBitmap == null) return ""

        // Redimensionăm la max 220px lățime pentru a ocupa doar câțiva KB în Firestore
        val maxDim = 220f
        val ratio = (maxDim / kotlin.math.max(originalBitmap.width, originalBitmap.height)).coerceAtMost(1f)
        val targetW = (originalBitmap.width * ratio).toInt()
        val targetH = (originalBitmap.height * ratio).toInt()
        val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, targetW, targetH, true)

        val outputStream = ByteArrayOutputStream()
        scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
        val bytes = outputStream.toByteArray()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        ""
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HartaUtilajeFluxScreen(
    firestore: FirebaseFirestore,
    userData: Map<String, Any>,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    var utilaje by remember { mutableStateOf<List<UtilajModel>>(emptyList()) }
    var ateliere by remember { mutableStateOf<List<AtelierModel>>(emptyList()) }
    var conexiuni by remember { mutableStateOf<List<ConexiuneFlux>>(emptyList()) }
    var comenziModele by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var istoricRaportari by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var mentenanteSalvate by remember { mutableStateOf<List<EvenimentMentenanta>>(emptyList()) }
    var schimbariScule by remember { mutableStateOf<List<SchimbareScula>>(emptyList()) }
    var modelSelectatId by remember { mutableStateOf("TOATE") }

    // Filtru Timp Raportare: "ASTAZI", "SAPTAMANA", "LUNA", "DATA_EXACTA"
    var filtruPerioadaRaportare by remember { mutableStateOf("LUNA") }
    var dataExactaSelectata by remember { mutableStateOf("") }

    // Zoom & Pan Canvas
    var scale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Dialoguri & Moduri
    var dialogAdaugaUtilajDeschis by remember { mutableStateOf(false) }
    var utilajInEditare by remember { mutableStateOf<UtilajModel?>(null) }
    var dialogParametricDeschis by remember { mutableStateOf(false) }
    var dialogFazeDeschis by remember { mutableStateOf(false) }
    var utilajSelectatPtFaze by remember { mutableStateOf<UtilajModel?>(null) }
    var dialogAdaugaAtelierDeschis by remember { mutableStateOf(false) }
    var atelierInEditare by remember { mutableStateOf<AtelierModel?>(null) }

    // Mod conectare
    var modConectareActiv by remember { mutableStateOf(false) }
    var utilajSursaConexiune by remember { mutableStateOf<UtilajModel?>(null) }
    var dialogConfirmareConexiune by remember { mutableStateOf(false) }
    var utilajDestinatieConexiune by remember { mutableStateOf<UtilajModel?>(null) }
    var fazaSelectataConexiune by remember { mutableStateOf("") }
    var reperSelectatConexiune by remember { mutableStateOf("") }

    // Mod read-only (fără click pe carduri)
    var modReadOnly by remember { mutableStateOf(false) }

    // Utilajele, atelierele și liniile de pe hartă le modifică doar ADMIN
    val poateEditaHarta = poateModificaHarta(userData)

    var statusMesaj by remember { mutableStateOf("") }

    // 1. Ascultăm baza de date pentru Nomenclator / Comenzi (rețete BOM, piese, faze) și Raportări
    LaunchedEffect(Unit) {
        firestore.collection("comenzi_productie").addSnapshotListener { snap, _ ->
            if (snap != null) {
                comenziModele = snap.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
            }
        }
        firestore.collection("istoric_productie").addSnapshotListener { snap, _ ->
            if (snap != null) {
                istoricRaportari = snap.documents.map { (it.data ?: emptyMap<String, Any>()) + ("idDoc" to it.id) }
            }
        }
        // Istoricul mentenanțelor (cine și când a resetat contorul)
        firestore.collection("istoric_mentenanta").addSnapshotListener { snap, _ ->
            if (snap != null) {
                mentenanteSalvate = snap.documents.map { doc ->
                    EvenimentMentenanta(
                        utilajId = doc.getString("utilajId") ?: "",
                        utilajNume = doc.getString("utilajNume") ?: "",
                        timestamp = (doc.get("timestamp") as? Number)?.toLong() ?: 0L,
                        oreLaResetare = (doc.get("oreLaResetare") as? Number)?.toFloat() ?: 0f,
                        efectuatDe = doc.getString("numeOperator") ?: "",
                        functie = doc.getString("functie") ?: "",
                        resetAnterior = (doc.get("resetAnterior") as? Number)?.toLong() ?: 0L,
                        bifate = (doc.get("checklistBifate") as? List<*>)?.map { it.toString() } ?: emptyList(),
                        nebifate = (doc.get("checklistNebifate") as? List<*>)?.map { it.toString() } ?: emptyList()
                    )
                }
            }
        }
        // Istoricul schimbărilor de scule
        firestore.collection("istoric_scule").addSnapshotListener { snap, _ ->
            if (snap != null) {
                schimbariScule = snap.documents.map { citesteSchimbareScula(it.data.orEmpty()) }.sortedByDescending { it.timestamp }
            }
        }
        // Ascultăm atelierele salvate pe hartă
        firestore.collection("harta_ateliere").addSnapshotListener { snap, _ ->
            if (snap != null) {
                ateliere = snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    AtelierModel(
                        id = doc.id,
                        nume = data["nume"]?.toString() ?: "Atelier",
                        posX = (data["posX"] as? Number)?.toFloat() ?: 50f,
                        posY = (data["posY"] as? Number)?.toFloat() ?: 50f,
                        latime = (data["latime"] as? Number)?.toFloat() ?: 400f,
                        inaltime = (data["inaltime"] as? Number)?.toFloat() ?: 300f,
                        culoareHex = (data["culoareHex"] as? Number)?.toLong() ?: 0xFFE0F2F1L
                    )
                }
            }
        }
        // Ascultăm utilajele salvate pe hartă
        firestore.collection("harta_utilaje").addSnapshotListener { snap, _ ->
            if (snap != null) {
                utilaje = snap.documents.mapNotNull { doc -> doc.data?.let { citesteUtilaj(doc.id, it) } }
            }
        }
        // Ascultăm conexiunile de flux
        firestore.collection("harta_flux_conexiuni").addSnapshotListener { snap, _ ->
            if (snap != null) {
                conexiuni = snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    ConexiuneFlux(
                        id = doc.id,
                        fromUtilajId = data["fromUtilajId"]?.toString() ?: "",
                        toUtilajId = data["toUtilajId"]?.toString() ?: "",
                        fazaNume = data["fazaNume"]?.toString() ?: "",
                        reperId = data["reperId"]?.toString() ?: "",
                        descriere = data["descriere"]?.toString() ?: ""
                    )
                }
            }
        }
    }

    // Extragem toate fazele și reperele din rețetele BOM ale modelelor
    val fazeDinBom = remember(comenziModele, modelSelectatId) {
        val modeleFiltrate = if (modelSelectatId == "TOATE") comenziModele else comenziModele.filter { it["idDoc"] == modelSelectatId || it["modelId"] == modelSelectatId }
        val fazeSet = mutableSetOf<String>()
        modeleFiltrate.forEach { c ->
            val bom = c["retetaBOM"] as? List<*> ?: emptyList<Any>()
            bom.forEach { nod ->
                val m = nod as? Map<*, *> ?: return@forEach
                val fz = m["fazaPrelucrare"]?.toString()?.trim() ?: ""
                if (fz.isNotEmpty()) {
                    fazeSet.addAll(fz.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                }
                val fzList = (m["fazeList"] as? List<*>)?.map { it.toString().trim() } ?: emptyList()
                fazeSet.addAll(fzList.filter { it.isNotEmpty() })
            }
        }
        // Faze standard din ateliere dacă BOM-ul nu are destule
        fazeSet.addAll(listOf("Frezare", "Găurire", "Șlefuire", "Debitare", "Formatizare", "Asamblare Montaj", "Finisaj / Vopsire", "Tapițerie / Ambalaj"))
        fazeSet.sorted()
    }

    val repereDinBom = remember(comenziModele, modelSelectatId) {
        val modeleFiltrate = if (modelSelectatId == "TOATE") comenziModele else comenziModele.filter { it["idDoc"] == modelSelectatId || it["modelId"] == modelSelectatId }
        val repList = mutableListOf<Pair<String, String>>()
        modeleFiltrate.forEach { c ->
            extindeRetetaCuFaze(c["retetaBOM"] as? List<*>).forEach { m ->
                val idR = m["reperId"]?.toString() ?: ""
                val d = m["denumirePiesa"]?.toString() ?: idR
                if (idR.isNotEmpty()) repList.add(idR to d)
            }
        }
        repList.distinctBy { it.first }
    }

    // Din toate rețetele, ca piesele atașate să aibă nume și când harta e filtrată pe un produs
    val infoToateReperele = remember(comenziModele) { infoRepere(comenziModele) }

    // Calculăm statistica: realizat, țintă plan, procent producție, capacitate timp și procent de acoperire
    val progresUtilajeMap = remember(utilaje, comenziModele, istoricRaportari, modelSelectatId, filtruPerioadaRaportare, dataExactaSelectata) {
        val rez = mutableMapOf<String, StatisticaUtilaj>()

        val fusOrarRo = TimeZone.getTimeZone("Europe/Bucharest")
        val calInceputAzi = Calendar.getInstance(fusOrarRo).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val acumMs = System.currentTimeMillis()
        val msPerZi = 24L * 3600L * 1000L
        val sdfDataExacta = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { timeZone = fusOrarRo }

        // Filtrăm înregistrările din istoric conform perioadei alese
        val istoricFiltrat = istoricRaportari.filter { rap ->
            val ts = (rap["timestamp"] as? Number)?.toLong() ?: 0L
            when (filtruPerioadaRaportare) {
                "ASTAZI" -> ts >= calInceputAzi
                "SAPTAMANA" -> ts >= (acumMs - 7L * msPerZi)
                "DATA_EXACTA" -> {
                    if (dataExactaSelectata.isEmpty() || ts == 0L) false
                    else sdfDataExacta.format(Date(ts)) == dataExactaSelectata
                }
                else -> ts >= (acumMs - 30L * msPerZi) // "LUNA"
            }
        }

        val comenziRelevante = if (modelSelectatId == "TOATE") {
            comenziModele.filter { it["stare"]?.toString() == "In Lucru" || it["stare"] == null }
        } else {
            comenziModele.filter { it["idDoc"] == modelSelectatId || it["modelId"] == modelSelectatId }
        }

        val toateReperele = comenziModele.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
        utilaje.map { cuPieseDinAlteAteliere(it, toateReperele) }.forEach { utilaj ->
            var tintaTotala = 0
            var realizatTotal = 0
            var timpTotalNecesarSecunde = 0L

            comenziRelevante.forEach { comanda ->
                val cantScaune = (comanda["cantitateScaune"] as? Number)?.toInt() ?: 0
                val tsLansare = (comanda["timestampLansare"] as? Number)?.toLong() ?: 0L
                extindeRetetaCuFaze(comanda["retetaBOM"] as? List<*>).forEach { comp ->
                    val reperId = comp["reperId"]?.toString() ?: ""
                    val cantPerScaun = (comp["cantitateNecesara"] as? Number)?.toInt() ?: 1

                    val areFazeSuccesive = ((comp["fazeReper"] as? List<*>)?.size ?: 0) > 1

                    if (reperApartineUtilajului(utilaj, comp)) {
                        val tintaPiesa = cantScaune * cantPerScaun
                        tintaTotala += tintaPiesa

                        val durataSecundePiesa = durataReperSecunde(utilaj, comp)

                        // Piesa atașată din alt atelier se raportează în atelierul ei
                        val atelierRaportare = if (reperId in utilaj.pieseAltAtelier) atelierPiesa(comp) else utilaj.atelier

                        // Realizările din perioada selectată, din atelierul utilajului, raportate după lansarea comenzii
                        val realizatPiesa = istoricFiltrat.filter { rap ->
                            val rId = rap["articolId"]?.toString() ?: ""
                            val rFz = rap["numeFaza"]?.toString() ?: ""
                            val rAt = rap["atelier"]?.toString() ?: ""
                            val rTs = (rap["timestamp"] as? Number)?.toLong() ?: 0L

                            val matchPiesa = rId == reperId
                            val matchFaza = utilaj.fazeAsociate.any { fz -> rFz.contains(fz, ignoreCase = true) }
                            val matchAtelier = atelierRaportare.isEmpty() || rAt.equals(atelierRaportare, ignoreCase = true)

                            (matchPiesa || (matchFaza && !areFazeSuccesive)) && matchAtelier && (tsLansare == 0L || rTs >= tsLansare)
                        }.sumOf { (it["cantitateOk"] as? Number)?.toInt() ?: 0 }

                        realizatTotal += realizatPiesa

                        // Timpul efectiv lucrat calculat pe baza cantității raportate în perioada aleasă (ex: Azi)
                        timpTotalNecesarSecunde += (realizatPiesa.toLong() * durataSecundePiesa.toLong())
                    }
                }
            }

            val procentProd = if (tintaTotala > 0) {
                ((realizatTotal.toFloat() / tintaTotala.toFloat()) * 100f).coerceAtMost(100f)
            } else if (realizatTotal > 0) 100f else 0f

            // Calcul capacitate disponibilă a utilajului în funcție de numărul de schimburi și perioada selectată
            val factorPerioada = when (filtruPerioadaRaportare) {
                "SAPTAMANA" -> 5f // 5 zile lucrătoare pe săptămână
                "LUNA" -> 21f    // ~21 zile lucrătoare pe lună
                else -> 1f       // "ASTAZI" sau "DATA_EXACTA"
            }
            val capacitateOreDisponibila = utilaj.numarSchimburi * utilaj.orePerSchimb * factorPerioada
            val timpEfectivOre = timpTotalNecesarSecunde.toFloat() / 3600f
            val procentAcoperire = if (capacitateOreDisponibila > 0f) {
                (timpEfectivOre / capacitateOreDisponibila) * 100f
            } else 0f

            rez[utilaj.id] = StatisticaUtilaj(
                realizatBuc = realizatTotal,
                tintaBuc = tintaTotala,
                procentProductie = procentProd,
                timpNecesarOre = timpEfectivOre,
                capacitateDisponibilaOre = capacitateOreDisponibila,
                procentAcoperire = procentAcoperire
            )
        }
        rez
    }

    // Orele de la ultima mentenanță nu depind de filtrele de produs și perioadă
    val oreMentenantaMap = remember(utilaje, comenziModele, istoricRaportari) {
        val repere = comenziModele.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
        utilaje.associate { it.id to oreDeLaMentenanta(it, repere, istoricRaportari) }
    }
    var utilajMentenantaId by remember { mutableStateOf<String?>(null) }

    // Orele fiecărei scule de la ultima schimbare: utilaj -> sculă -> ore
    val oreSculeMap = remember(utilaje, comenziModele, istoricRaportari) {
        val repere = comenziModele.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
        utilaje.associate { u -> u.id to u.scule.associate { it.id to oreScula(u, it, repere, istoricRaportari) } }
    }
    var utilajSculeId by remember { mutableStateOf<String?>(null) }

    // Drepturi: mentenanța ține de inginerul de mentenanță, sculele de responsabilul de scule al sectorului
    val areDreptMentenanta = poateModificaMentenanta(userData)
    val utilajeCuDreptScule = remember(utilaje, comenziModele, userData) {
        val repere = comenziModele.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
        utilaje.filter { poateModificaScule(userData, sectoareUtilaj(it, repere)) }.map { it.id }.toSet()
    }

    fun lucrariCuProduse(utilaj: UtilajModel) = lucrariUtilaj(utilaj, comenziModele.flatMap { model ->
        extindeRetetaCuFaze(model["retetaBOM"] as? List<*>).map { it + ("modelNume" to (model["modelNume"] ?: "")) }
    })

    fun genereazaRaportScule(doarVizualizare: Boolean) {
        try {
            exportaRaportScule(context, utilaje.map { SculeRaport(it, oreSculeMap[it.id].orEmpty(), lucrariCuProduse(it)) }, schimbariScule, doarVizualizare)
        } catch (e: Exception) {
            statusMesaj = "Eroare la generarea PDF: ${e.message}"
        }
    }

    fun genereazaRaportMentenanta(doarVizualizare: Boolean) {
        try {
            val repere = comenziModele.flatMap { extindeRetetaCuFaze(it["retetaBOM"] as? List<*>) }
            val istoric = istoricMentenantaComplet(utilaje, mentenanteSalvate) { utilaj, pana ->
                oreDeLaMentenanta(
                    utilaj.copy(mentenantaResetTimestamp = 0L),
                    repere,
                    istoricRaportari.filter { ((it["timestamp"] as? Number)?.toLong() ?: 0L) <= pana }
                )
            }
            exportaRaportMentenanta(context, utilaje, oreMentenantaMap, istoric, doarVizualizare)
        } catch (e: Exception) {
            statusMesaj = "Eroare la generarea PDF: ${e.message}"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("🗺️ Hartă Utilaje", fontWeight = FontWeight.Bold, fontSize = 16.sp)

                    }
                },


                actions = {
                    IconButton(onClick = { scale = 1f; panOffset = Offset.Zero }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reset Zoom", tint = Color.White)
                    }
                    if (poateEditaHarta) Button(
                        onClick = {
                            modConectareActiv = !modConectareActiv
                            utilajSursaConexiune = null
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (modConectareActiv) Color(0xFFFFB300) else Color(0xFF004D40)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(if (modConectareActiv) "ConectActiv ⚡" else "Conectare 🔗", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { modReadOnly = !modReadOnly },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (modReadOnly) Color(0xFF607D8B) else Color(0xFF455A64)
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        Text(if (modReadOnly) "Read-Only 🔒" else "Edit ✏️", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (poateEditaHarta) IconButton(onClick = { dialogAdaugaAtelierDeschis = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Adaugă Atelier", tint = Color.White)
                    }
                    if (poateEditaHarta) IconButton(onClick = { dialogAdaugaUtilajDeschis = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Adaugă Utilaj", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF00695C), titleContentColor = Color.White)
            )
        }
    ) { paddingVals ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingVals)
                .background(Color(0xFFECEFF1))
        ) {
            // --- BARĂ DE CONTROL & FILTRE RAPIDE ---
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                shadowElevation = 3.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                    // Rând 1: Selector Model BOM & Instrucțiuni / Statistici
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Selector Model / Produs BOM
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Produs: ", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                            var expandatMenuModel by remember { mutableStateOf(false) }
                            val numeModelSelectat = if (modelSelectatId == "TOATE") "Toate Produsele" else comenziModele.find { it["idDoc"] == modelSelectatId || it["modelId"] == modelSelectatId }?.get("modelNume")?.toString() ?: modelSelectatId

                            OutlinedButton(
                                onClick = { expandatMenuModel = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(numeModelSelectat.take(18), fontSize = 10.5.sp, maxLines = 1)
                            }
                            DropdownMenu(expanded = expandatMenuModel, onDismissRequest = { expandatMenuModel = false }) {
                                DropdownMenuItem(text = { Text("Toate Produsele") }, onClick = { modelSelectatId = "TOATE"; expandatMenuModel = false })
                                comenziModele.forEach { c ->
                                    val idM = c["idDoc"]?.toString() ?: ""
                                    val nM = c["modelNume"]?.toString() ?: idM
                                    DropdownMenuItem(text = { Text(nM) }, onClick = { modelSelectatId = idM; expandatMenuModel = false })
                                }
                            }
                        }

                        // Statistici & instrucțiuni
                        Text(
                            text = if (modConectareActiv) {
                                if (utilajSursaConexiune == null) "Apasă pe utilajul SURSĂ" else "Apasă pe utilajul DESTINAȚIE"
                            } else {
                                "Ateliere: ${ateliere.size} • Utilaje: ${utilaje.size} • Linii: ${conexiuni.size}"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (modConectareActiv) Color(0xFFD84315) else Color(0xFF00796B)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // Rând 2: Filtru Perioadă Raportare Producție (Zi, Săptămână, Lună, Dată Exactă)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Raportat:", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.Gray)

                        listOf(
                            "ASTAZI" to "Azi",
                            "SAPTAMANA" to "Săpt.",
                            "LUNA" to "Lună"
                        ).forEach { (cod, eticheta) ->
                            FilterChip(
                                selected = filtruPerioadaRaportare == cod,
                                onClick = {
                                    filtruPerioadaRaportare = cod
                                    dataExactaSelectata = ""
                                },
                                label = { Text(eticheta, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                            )
                        }

                        // Buton pentru alegerea unei date exacte (DatePicker)
                        FilterChip(
                            selected = filtruPerioadaRaportare == "DATA_EXACTA",
                            onClick = {
                                val calSelector = Calendar.getInstance()
                                if (dataExactaSelectata.isNotEmpty()) {
                                    try {
                                        val parti = dataExactaSelectata.split(".")
                                        if (parti.size == 3) {
                                            calSelector.set(Calendar.DAY_OF_MONTH, parti[0].toInt())
                                            calSelector.set(Calendar.MONTH, parti[1].toInt() - 1)
                                            calSelector.set(Calendar.YEAR, parti[2].toInt())
                                        }
                                    } catch (_: Exception) {}
                                }
                                DatePickerDialog(
                                    context,
                                    { _, an, luna, zi ->
                                        dataExactaSelectata = String.format(Locale.getDefault(), "%02d.%02d.%04d", zi, luna + 1, an)
                                        filtruPerioadaRaportare = "DATA_EXACTA"
                                    },
                                    calSelector.get(Calendar.YEAR),
                                    calSelector.get(Calendar.MONTH),
                                    calSelector.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            },
                            label = {
                                Text(
                                    text = if (dataExactaSelectata.isNotEmpty()) "📅 $dataExactaSelectata" else "📅 Alege Zi",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        )
                    }
                }
            }

            if (statusMesaj.isNotEmpty()) {
                Surface(
                    color = Color(0xFFE8F5E9),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusMesaj, fontSize = 12.sp, color = Color(0xFF2E7D32), fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = { statusMesaj = "" }, modifier = Modifier.size(20.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "Închide", tint = Color.Gray, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            AvertizareScule(utilaje, oreSculeMap, onUtilaj = { if (!modReadOnly) utilajSculeId = it })

            // Fiecare raport are lângă el butonul care îl deschide direct
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf<Pair<String, (Boolean) -> Unit>>(
                    "📄 RAPORT MENTENANȚĂ" to { doarVizualizare -> genereazaRaportMentenanta(doarVizualizare) },
                    "🛠️ RAPORT SCULE" to { doarVizualizare -> genereazaRaportScule(doarVizualizare) }
                ).forEach { (text, genereaza) ->
                    Button(
                        onClick = { genereaza(false) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF37474F)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(text, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { genereaza(true) },
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Text("VEZI", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF37474F), maxLines = 1)
                    }
                }
            }

            // --- ZONA INTERACTIVĂ A HĂRȚII / CANVAS CU ZOOM & PAN ---
            val densitate = LocalDensity.current.density
            val legaturi = remember(conexiuni, utilaje, repereDinBom, densitate) {
                legaturiFlux(conexiuni, utilaje, repereDinBom.toMap(), densitate)
            }
            val transformableState = rememberTransformableState { zoomChange, offsetChange, _ ->
                scale = (scale * zoomChange).coerceIn(0.4f, 2.5f)
                panOffset += offsetChange
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .transformable(state = transformableState)
                    .background(Color(0xFFF5F7FA))
            ) {
                // 1. Desemnăm Grid de fundal și Conexiunile / Săgețile de flux
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = panOffset.x,
                            translationY = panOffset.y
                        )
                ) {
                    // Grid subtil
                    val gridSize = 40f * pixeliPeUnitate(densitate)
                    val w = size.width * 3
                    val h = size.height * 3
                    var curX = -w
                    while (curX < w) {
                        drawLine(Color(0xFFE0E0E0), Offset(curX, -h), Offset(curX, h), strokeWidth = 0.8f)
                        curX += gridSize
                    }
                    var curY = -h
                    while (curY < h) {
                        drawLine(Color(0xFFE0E0E0), Offset(-w, curY), Offset(w, curY), strokeWidth = 0.8f)
                        curY += gridSize
                    }

                }

                // 2. Dreptunghiurile Atelierelor (Containere pentru utilaje)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = panOffset.x,
                            translationY = panOffset.y
                        )
                ) {
                    ateliere.forEach { atelier ->
                        AtelierContainerView(
                            atelier = atelier,
                            modReadOnly = modReadOnly || !poateEditaHarta,
                            onPozitieSchimbata = { nouX, nouY ->
                                val idx = ateliere.indexOfFirst { it.id == atelier.id }
                                if (idx != -1) {
                                    val ateliereActualizate = ateliere.toMutableList()
                                    ateliereActualizate[idx] = atelier.copy(posX = nouX, posY = nouY)
                                    ateliere = ateliereActualizate
                                }
                                firestore.collection("harta_ateliere").document(atelier.id).set(
                                    mapOf("posX" to nouX, "posY" to nouY),
                                    SetOptions.merge()
                                )
                            },
                            onEdit = {
                                atelierInEditare = atelier
                                dialogAdaugaAtelierDeschis = true
                            },
                            onSterge = {
                                firestore.collection("harta_ateliere").document(atelier.id).delete()
                                statusMesaj = "Atelierul '${atelier.nume}' a fost șters!"
                            }
                        )
                    }
                }

                // 3. Liniile de flux: peste ateliere, sub utilaje
                LiniiFlux(legaturi, Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = panOffset.x, translationY = panOffset.y))

                // 4. Dreptunghiurile Utilajelor (Interactive pe ecran)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = panOffset.x,
                            translationY = panOffset.y
                        )
                ) {
                    utilaje.forEach { utilaj ->
                        val progresInfo = progresUtilajeMap[utilaj.id] ?: StatisticaUtilaj()
                        UtilajCardView(
                            utilaj = utilaj,
                            statistica = progresInfo,
                            oreMentenanta = oreMentenantaMap[utilaj.id] ?: 0f,
                            onMentenanta = { if (!modConectareActiv) utilajMentenantaId = utilaj.id },
                            areDreptMentenanta = areDreptMentenanta,
                            areDreptScule = utilaj.id in utilajeCuDreptScule,
                            oreScule = oreSculeMap[utilaj.id].orEmpty(),
                            onScule = { if (!modConectareActiv) utilajSculeId = utilaj.id },
                            esteSursaConexiune = utilajSursaConexiune?.id == utilaj.id,
                            modReadOnly = modReadOnly,
                            poateEdita = poateEditaHarta,
                            onPozitieSchimbata = { nouX, nouY ->
                                // Salvăm poziția nouă (drag & drop) în Firestore
                                val idx = utilaje.indexOfFirst { it.id == utilaj.id }
                                if (idx != -1) {
                                    val utilajeActualizate = utilaje.toMutableList()
                                    utilajeActualizate[idx] = utilaj.copy(posX = nouX, posY = nouY)
                                    utilaje = utilajeActualizate
                                }
                                firestore.collection("harta_utilaje").document(utilaj.id).set(
                                    mapOf("posX" to nouX, "posY" to nouY),
                                    SetOptions.merge()
                                )
                            },
                            onClick = {
                                if (!poateEditaHarta) {
                                    statusMesaj = "🔒 Doar ADMIN poate modifica utilajele."
                                } else if (modConectareActiv) {
                                    if (utilajSursaConexiune == null) {
                                        utilajSursaConexiune = utilaj
                                    } else if (utilajSursaConexiune?.id != utilaj.id) {
                                        utilajDestinatieConexiune = utilaj
                                        dialogConfirmareConexiune = true
                                    }
                                } else {
                                    utilajSelectatPtFaze = utilaj
                                    dialogFazeDeschis = true
                                }
                            },
                            onEditParametric = {
                                utilajInEditare = utilaj
                                dialogParametricDeschis = true
                            },
                            onSterge = {
                                firestore.collection("harta_utilaje").document(utilaj.id).delete()
                                // Ștergem și conexiunile asociate
                                conexiuni.filter { it.fromUtilajId == utilaj.id || it.toUtilajId == utilaj.id }.forEach {
                                    firestore.collection("harta_flux_conexiuni").document(it.id).delete()
                                }
                                statusMesaj = "Utilajul '${utilaj.nume}' a fost șters!"
                            }
                        )
                    }
                }

                // 5. Numele fazelor transferate, deasupra utilajelor ca să rămână lizibile
                EticheteFlux(legaturi, Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = panOffset.x, translationY = panOffset.y))
            }
        }
    }

    // --- DIALOG 0: ADĂUGARE/EDITARE ATELIER ---
    if (dialogAdaugaAtelierDeschis) {
        DialogAdaugaAtelier(
            atelier = atelierInEditare,
            onDismiss = {
                dialogAdaugaAtelierDeschis = false
                atelierInEditare = null
            },
            onConfirm = { atelierSalvat ->
                if (atelierInEditare == null) {
                    // Adăugare nouă
                    firestore.collection("harta_ateliere").document(atelierSalvat.id).set(
                        mapOf(
                            "nume" to atelierSalvat.nume,
                            "posX" to atelierSalvat.posX,
                            "posY" to atelierSalvat.posY,
                            "latime" to atelierSalvat.latime,
                            "inaltime" to atelierSalvat.inaltime,
                            "culoareHex" to atelierSalvat.culoareHex
                        )
                    ).addOnSuccessListener {
                        statusMesaj = "Atelierul '${atelierSalvat.nume}' a fost adăugat!"
                    }
                } else {
                    // Editare existent
                    firestore.collection("harta_ateliere").document(atelierSalvat.id).set(
                        mapOf(
                            "nume" to atelierSalvat.nume,
                            "posX" to atelierSalvat.posX,
                            "posY" to atelierSalvat.posY,
                            "latime" to atelierSalvat.latime,
                            "inaltime" to atelierSalvat.inaltime,
                            "culoareHex" to atelierSalvat.culoareHex
                        ),
                        SetOptions.merge()
                    ).addOnSuccessListener {
                        statusMesaj = "Atelierul '${atelierSalvat.nume}' a fost actualizat!"
                    }
                }
                dialogAdaugaAtelierDeschis = false
                atelierInEditare = null
            }
        )
    }

    // --- DIALOG 1: ADĂUGARE UTILAJ NOU ---
    if (dialogAdaugaUtilajDeschis) {
        DialogAdaugareUtilaj(
            fazeDisponibile = fazeDinBom,
            onDismiss = { dialogAdaugaUtilajDeschis = false },
            onConfirm = { nouUtilaj ->
                firestore.collection("harta_utilaje").document(nouUtilaj.id).set(
                    mapOf(
                        "nume" to nouUtilaj.nume,
                        "cod" to nouUtilaj.cod,
                        "descriere" to nouUtilaj.descriere,
                        "posX" to nouUtilaj.posX,
                        "posY" to nouUtilaj.posY,
                        "latime" to nouUtilaj.latime,
                        "inaltime" to nouUtilaj.inaltime,
                        "fazeAsociate" to nouUtilaj.fazeAsociate,
                        "atelier" to nouUtilaj.atelier,
                        "culoareHex" to nouUtilaj.culoareHex
                    )
                ).addOnSuccessListener {
                    statusMesaj = "Utilajul '${nouUtilaj.nume}' a fost adăugat pe hartă!"
                }
                dialogAdaugaUtilajDeschis = false
            }
        )
    }

    // --- DIALOG 2: POZIȚIONARE PARAMETRICĂ & DIMENSIUNI UTILAJ ---
    if (dialogParametricDeschis && utilajInEditare != null) {
        DialogEditareParametrica(
            utilaj = utilajInEditare!!,
            onDismiss = { dialogParametricDeschis = false; utilajInEditare = null },
            onConfirm = { uActualizat ->
                firestore.collection("harta_utilaje").document(uActualizat.id).set(
                    mapOf(
                        "nume" to uActualizat.nume,
                        "cod" to uActualizat.cod,
                        "descriere" to uActualizat.descriere,
                        "posX" to uActualizat.posX,
                        "posY" to uActualizat.posY,
                        "latime" to uActualizat.latime,
                        "inaltime" to uActualizat.inaltime,
                        "numarSchimburi" to uActualizat.numarSchimburi,
                        "orePerSchimb" to uActualizat.orePerSchimb,
                        "atelier" to uActualizat.atelier,
                        "imagineBase64" to uActualizat.imagineBase64
                    ),
                    SetOptions.merge()
                ).addOnSuccessListener {
                    statusMesaj = "Parametrii utilajului au fost actualizați!"
                }
                dialogParametricDeschis = false
                utilajInEditare = null
            }
        )
    }

    // --- DIALOG 3: GESTIONARE FAZE & REPERE ASOCIATE UTILAJULUI ---
    if (dialogFazeDeschis && utilajSelectatPtFaze != null) {
        val targetUtilaj = utilajSelectatPtFaze!!
        DialogGestionareFazeUtilaj(
            utilaj = targetUtilaj,
            toateFazeleBOM = fazeDinBom,
            toateRepereleBOM = repereDinBom,
            infoRepere = infoToateReperele,
            conexiuniExistente = conexiuni.filter { it.fromUtilajId == targetUtilaj.id || it.toUtilajId == targetUtilaj.id },
            toateUtilajele = utilaje,
            onDismiss = {
                dialogFazeDeschis = false
                utilajSelectatPtFaze = null
            },
            onSalveazaFazeSiPiese = { fazeNoi, pieseNoi, durateNoi, fazePieseNoi ->
                val idU = targetUtilaj.id
                val numeU = targetUtilaj.nume
                dialogFazeDeschis = false
                utilajSelectatPtFaze = null

                try {
                    firestore.collection("harta_utilaje").document(idU).set(
                        mapOf(
                            "fazeAsociate" to ArrayList(fazeNoi),
                            "pieseAsociate" to ArrayList(pieseNoi),
                            "durateOperareSecunde" to durateNoi,
                            "fazePiese" to fazePieseNoi.mapValues { (_, faze) -> faze.map { mapOf("nume" to it.nume, "secunde" to it.secunde) } }
                        ),
                        // Înlocuiește câmpurile întregi: cu merge simplu, fazele șterse ar rămâne în baza de date
                        SetOptions.mergeFields("fazeAsociate", "pieseAsociate", "durateOperareSecunde", "fazePiese")
                    ).addOnSuccessListener {
                        statusMesaj = "Fazele, piesele și timpii de operare pentru '$numeU' au fost salvate!"
                    }.addOnFailureListener { e ->
                        statusMesaj = "Eroare la salvare: ${e.message}"
                    }
                } catch (e: Exception) {
                    statusMesaj = "Eroare: ${e.message}"
                }
            },
            onStergeConexiune = { idConexiune ->
                firestore.collection("harta_flux_conexiuni").document(idConexiune).delete()
            }
        )
    }

    // --- DIALOG MENTENANȚĂ: ORE LUCRATE, INTERVAL ȘI RESETARE ---
    utilaje.find { it.id == utilajMentenantaId }?.let { utilaj ->
        fun salveazaChecklist(date: Map<String, Any>) {
            firestore.collection("harta_utilaje").document(utilaj.id).set(date, SetOptions.merge())
                .addOnFailureListener { e -> statusMesaj = "Eroare la salvare: ${e.message}" }
        }
        fun salveaza(date: Map<String, Any>, mesaj: String) {
            firestore.collection("harta_utilaje").document(utilaj.id).set(date, SetOptions.merge())
                .addOnSuccessListener { statusMesaj = mesaj }
                .addOnFailureListener { e -> statusMesaj = "Eroare la salvare: ${e.message}" }
            utilajMentenantaId = null
        }
        DialogMentenanta(
            utilaj = utilaj,
            ore = oreMentenantaMap[utilaj.id] ?: 0f,
            poateModifica = areDreptMentenanta,
            onDismiss = { utilajMentenantaId = null },
            onBifeaza = { verificare, bifat ->
                salveazaChecklist(mapOf("checklistBifate" to if (bifat) FieldValue.arrayUnion(verificare) else FieldValue.arrayRemove(verificare)))
            },
            onSchimbaLista = { lista -> salveazaChecklist(mapOf("checklistMentenanta" to lista)) },
            onSalveazaInterval = { interval -> salveaza(mapOf("mentenantaIntervalOre" to interval), "Intervalul de mentenanță a fost salvat!") },
            onReseteaza = {
                val acum = System.currentTimeMillis()
                val username = userData["username"]?.toString() ?: ""
                val (bifate, nebifate) = imparteChecklist(utilaj.checklistMentenanta, utilaj.checklistBifate)
                // Resetarea și înregistrarea ei în istoric se salvează împreună
                firestore.batch()
                    .set(firestore.collection("harta_utilaje").document(utilaj.id), mapOf("mentenantaResetTimestamp" to acum, "checklistBifate" to emptyList<String>()), SetOptions.merge())
                    .set(
                        firestore.collection("istoric_mentenanta").document("${utilaj.id}_$acum"),
                        mapOf(
                            "utilajId" to utilaj.id,
                            "utilajNume" to numeUtilajComplet(utilaj),
                            "timestamp" to acum,
                            "oreLaResetare" to (oreMentenantaMap[utilaj.id] ?: 0f),
                            "resetAnterior" to utilaj.mentenantaResetTimestamp,
                            "checklistBifate" to bifate,
                            "checklistNebifate" to nebifate,
                            "operator" to username,
                            "numeOperator" to (userData["nume"]?.toString()?.ifBlank { null } ?: username),
                            "functie" to (userData["functie"]?.toString() ?: "")
                        )
                    )
                    .commit()
                    .addOnSuccessListener { statusMesaj = "Mentenanța a fost înregistrată, iar contorul a fost resetat!" }
                    .addOnFailureListener { e -> statusMesaj = "Eroare la salvare: ${e.message}" }
                utilajMentenantaId = null
            }
        )
    }

    // --- DIALOG SCULE: FAZE, ȚINTĂ DE ORE ȘI SCHIMBARE ---
    utilaje.find { it.id == utilajSculeId }?.let { utilaj ->
        // Se scrie doar scula modificată, ca să nu se piardă schimbările făcute de alții la celelalte
        fun salveazaScula(sculaId: String, date: Any, mesaj: String) {
            firestore.collection("harta_utilaje").document(utilaj.id)
                .set(mapOf("scule" to mapOf(sculaId to date)), SetOptions.merge())
                .addOnSuccessListener { statusMesaj = mesaj }
                .addOnFailureListener { e -> statusMesaj = "Eroare la salvare: ${e.message}" }
        }
        val lucrari = remember(utilaj, comenziModele) {
            lucrariCuProduse(utilaj)
        }
        DialogScule(
            utilaj = utilaj,
            lucrari = lucrari,
            ore = oreSculeMap[utilaj.id].orEmpty(),
            poateModifica = utilaj.id in utilajeCuDreptScule,
            onDismiss = { utilajSculeId = null },
            onSalveaza = { scula ->
                val acum = System.currentTimeMillis()
                val date = mapOf("nume" to scula.nume, "tintaOre" to scula.tintaOre, "lucrari" to scula.lucrari)
                // O sculă nouă se numără din momentul adăugării; la modificare contorul rămâne
                if (scula.id.isEmpty()) salveazaScula("scula_$acum", date + ("resetTimestamp" to acum), "Scula ${scula.nume} a fost adăugată!")
                else salveazaScula(scula.id, date, "Scula ${scula.nume} a fost modificată!")
            },
            onSchimbata = { scula ->
                val acum = System.currentTimeMillis()
                val username = userData["username"]?.toString() ?: ""
                // Contorul și înregistrarea din istoric se salvează împreună
                firestore.batch()
                    .set(
                        firestore.collection("harta_utilaje").document(utilaj.id),
                        mapOf("scule" to mapOf(scula.id to mapOf("resetTimestamp" to acum))),
                        SetOptions.merge()
                    )
                    .set(
                        firestore.collection("istoric_scule").document("${utilaj.id}_${scula.id}_$acum"),
                        mapOf(
                            "utilajId" to utilaj.id,
                            "utilajNume" to numeUtilajComplet(utilaj),
                            "sculaId" to scula.id,
                            "sculaNume" to scula.nume,
                            "timestamp" to acum,
                            "oreLaSchimbare" to (oreSculeMap[utilaj.id]?.get(scula.id) ?: 0f),
                            "tintaOre" to scula.tintaOre,
                            "resetAnterior" to scula.resetTimestamp,
                            "operator" to username,
                            "numeOperator" to (userData["nume"]?.toString()?.ifBlank { null } ?: username),
                            "functie" to (userData["functie"]?.toString() ?: "")
                        )
                    )
                    .commit()
                    .addOnSuccessListener { statusMesaj = "Scula ${scula.nume} a fost schimbată, contorul pornește de la 0!" }
                    .addOnFailureListener { e -> statusMesaj = "Eroare la salvare: ${e.message}" }
            },
            onSterge = { scula -> salveazaScula(scula.id, FieldValue.delete(), "Scula ${scula.nume} a fost ștearsă!") }
        )
    }

    // --- DIALOG 4: CONFIRMARE CONEXIUNE ÎNTRE 2 UTILAJE ---
    if (dialogConfirmareConexiune && utilajSursaConexiune != null && utilajDestinatieConexiune != null) {
        AlertDialog(
            onDismissRequest = {
                dialogConfirmareConexiune = false
                utilajSursaConexiune = null
                utilajDestinatieConexiune = null
            },
            title = { Text("Stabilește Flux Tehnologic ➡️", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Conectezi: ${utilajSursaConexiune!!.nume} ➔ ${utilajDestinatieConexiune!!.nume}",
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF00695C)
                    )
                    Text("Selectează faza următoare transferată către acest utilaj:", fontSize = 12.sp, color = Color.Gray)

                    // Opțiuni faze din utilajul sursă sau din BOM
                    val optiuniFaze = (utilajSursaConexiune!!.fazeAsociate + fazeDinBom).distinct()
                    var dropFazaExp by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { dropFazaExp = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (fazaSelectataConexiune.isEmpty()) "Alege Faza de Lucru" else fazaSelectataConexiune)
                    }
                    DropdownMenu(expanded = dropFazaExp, onDismissRequest = { dropFazaExp = false }) {
                        optiuniFaze.forEach { fz ->
                            DropdownMenuItem(text = { Text(fz) }, onClick = { fazaSelectataConexiune = fz; dropFazaExp = false })
                        }
                    }

                    // Opțional Reper
                    var dropReperExp by remember { mutableStateOf(false) }
                    OutlinedButton(
                        onClick = { dropReperExp = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (reperSelectatConexiune.isEmpty()) "Toate Reperele (Opțional Reper)" else reperSelectatConexiune)
                    }
                    DropdownMenu(expanded = dropReperExp, onDismissRequest = { dropReperExp = false }) {
                        DropdownMenuItem(text = { Text("Toate Reperele") }, onClick = { reperSelectatConexiune = ""; dropReperExp = false })
                        repereDinBom.forEach { (rId, dNume) ->
                            DropdownMenuItem(text = { Text("$dNume ($rId)") }, onClick = { reperSelectatConexiune = rId; dropReperExp = false })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val idConn = "${utilajSursaConexiune!!.id}_${utilajDestinatieConexiune!!.id}_${System.currentTimeMillis()}"
                        firestore.collection("harta_flux_conexiuni").document(idConn).set(
                            mapOf(
                                "fromUtilajId" to utilajSursaConexiune!!.id,
                                "toUtilajId" to utilajDestinatieConexiune!!.id,
                                "fazaNume" to fazaSelectataConexiune,
                                "reperId" to reperSelectatConexiune,
                                "descriere" to "Flux ${utilajSursaConexiune!!.cod} -> ${utilajDestinatieConexiune!!.cod}"
                            )
                        ).addOnSuccessListener {
                            statusMesaj = "Flux tehnologic conectat cu succes!"
                        }
                        dialogConfirmareConexiune = false
                        utilajSursaConexiune = null
                        utilajDestinatieConexiune = null
                        fazaSelectataConexiune = ""
                        reperSelectatConexiune = ""
                        modConectareActiv = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
                ) {
                    Text("Conectează")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = {
                    dialogConfirmareConexiune = false
                    utilajSursaConexiune = null
                    utilajDestinatieConexiune = null
                }) {
                    Text("Anulează")
                }
            }
        )
    }
}

// ================= COMPONENTA VIZUALĂ: DREPTUNGHI UTILAJ =================
@Composable
fun UtilajCardView(
    utilaj: UtilajModel,
    statistica: StatisticaUtilaj,
    oreMentenanta: Float,
    onMentenanta: () -> Unit,
    areDreptMentenanta: Boolean,
    areDreptScule: Boolean,
    oreScule: Map<String, Float>,
    onScule: () -> Unit,
    esteSursaConexiune: Boolean,
    modReadOnly: Boolean,
    poateEdita: Boolean,
    onPozitieSchimbata: (Float, Float) -> Unit,
    onClick: () -> Unit,
    onEditParametric: () -> Unit,
    onSterge: () -> Unit
) {
    val realizat = statistica.realizatBuc
    val tinta = statistica.tintaBuc
    val procent = statistica.procentProductie
    val oreNecesar = statistica.timpNecesarOre
    val oreDisponibile = statistica.capacitateDisponibilaOre
    val procentAcoperire = statistica.procentAcoperire
    var descriereDeschisa by remember { mutableStateOf(false) }
    // Portocaliu când utilajul a ajuns la intervalul de mentenanță setat
    val culoareIdentificare = if (mentenantaAtinsa(oreMentenanta, utilaj.mentenantaIntervalOre)) Color(0xFFF57C00) else Color(utilaj.culoareHex)

    Box(
        modifier = Modifier
            .asezatPeHarta(utilaj.id, utilaj.posX, utilaj.posY, utilaj.latime, utilaj.inaltime, sePoateMuta = !modReadOnly && poateEdita, onMutat = onPozitieSchimbata)
            .then(if (!modReadOnly) {
                Modifier.clickable { onClick() }
            } else Modifier)
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = if (esteSursaConexiune) 3.dp else 1.5.dp,
                    color = if (esteSursaConexiune) Color(0xFFFF6D00) else Color(utilaj.culoareHex).copy(alpha = 0.8f),
                    shape = RoundedCornerShape(8.dp)
                ),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = if (esteSursaConexiune) 8.dp else 3.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header utilaj: Nume + Cod + Butoane acțiuni
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (utilaj.nume.isNotBlank()) {
                            Surface(
                                color = culoareIdentificare,
                                shape = RoundedCornerShape(4.dp),
                                modifier = Modifier.weight(1f, fill = false)
                            ) {
                                Text(
                                    text = utilaj.nume,
                                    color = Color.White,
                                    fontSize = 12.5.sp,
                                    lineHeight = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                        Surface(
                            color = culoareIdentificare,
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = utilaj.cod.uppercase(),
                                color = Color.White,
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                    if (!modReadOnly && poateEdita) {
                        Row {
                            IconButton(onClick = onEditParametric, modifier = Modifier.size(18.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color.Gray, modifier = Modifier.size(12.dp))
                            }
                            IconButton(onClick = onSterge, modifier = Modifier.size(18.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Șterge", tint = Color(0xFFC62828), modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }

                // Scule + numărul de repere + schimburi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EtichetaScule(utilaj.scule, oreScule, activ = !modReadOnly, poateModifica = areDreptScule, onClick = onScule, modifier = Modifier.weight(1f, fill = false))
                    if (utilaj.pieseAsociate.isNotEmpty()) {
                        Text(
                            // Pe cardurile înguste rămâne doar numărul, ca să încapă și schimburile
                            text = "🧩 ${utilaj.pieseAsociate.size}" + if (utilaj.latime >= 220f) " repere" else "",
                            fontSize = 12.sp,
                            color = Color(0xFF00796B),
                            maxLines = 1,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Surface(
                        color = Color(0xFFECEFF1),
                        shape = RoundedCornerShape(4.dp)
                    ) {
                        Text(
                            text = "⏱️ ${utilaj.numarSchimburi} Sch",
                            color = Color(0xFF37474F),
                            fontSize = 8.sp,
                            lineHeight = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 1.dp)
                        )
                    }
                    if (utilaj.descriere.isNotBlank()) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = "Descriere utilaj",
                            tint = Color(0xFF00838F),
                            modifier = Modifier.size(16.dp).clickable { descriereDeschisa = true }
                        )
                    }
                }

                // Descrierea ocupă doar spațiul rămas liber pe card; textul complet se deschide la apăsare
                if (utilaj.descriere.isNotBlank()) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                        val linii = with(LocalDensity.current) { (maxHeight.toPx() / 11.sp.toPx()).toInt() }
                        if (linii >= 1) {
                            Text(
                                text = utilaj.descriere,
                                fontSize = 9.sp,
                                lineHeight = 11.sp,
                                color = Color(0xFF455A64),
                                maxLines = linii,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth().clickable { descriereDeschisa = true }
                            )
                        }
                    }
                }

                // Imagine utilaj (dacă există)
                if (utilaj.imagineBase64.isNotBlank()) {
                    val bitmap = decodeBase64ToBitmap(utilaj.imagineBase64)
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Imagine ${utilaj.nume}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                }

                // Faze atașate
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    if (utilaj.fazeAsociate.isNotEmpty()) {
                        Text(
                            text = "⚙️ ${utilaj.fazeAsociate.joinToString(", ")}",
                            fontSize = 8.sp,
                            color = Color(0xFF455A64),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (utilaj.fazeAsociate.isEmpty() && utilaj.pieseAsociate.isEmpty()) {
                        Text("+ Atașează piese / faze", fontSize = 8.sp, color = Color(0xFF00838F), fontWeight = FontWeight.SemiBold)
                    }
                }

                // --- 1. BARA DE PROGRES PRODUCȚIE / RAPORTARE ---
                val culoareProgres = when {
                    procent >= 100f -> Color(0xFF2E7D32) // Verde finalizat
                    procent >= 50f -> Color(0xFF00838F)  // Turcoaz / Petrol
                    procent > 0f -> Color(0xFFF57C00)   // Portocaliu în lucru
                    else -> Color(0xFF9E9E9E)           // Gri inactiv
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (tinta > 0) "Prod: $realizat / $tinta buc" else if (realizat > 0) "Prod: $realizat buc" else "Prod: 0 buc",
                            fontSize = 7.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.DarkGray
                        )
                        Text(
                            text = "${procent.toInt()}%",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = culoareProgres
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    LinearProgressIndicator(
                        progress = { (procent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = culoareProgres,
                        trackColor = Color(0xFFECEFF1)
                    )
                }

                // --- 2. BARA DE PROGRES ACOPERIRE CAPACITATE (TIMP / SCHIMBURI) ---
                val culoareAcoperire = when {
                    procentAcoperire > 100f -> Color(0xFFD32F2F) // Roșu - Suprasolicitare / Gâtuire
                    procentAcoperire >= 75f -> Color(0xFFF57C00) // Portocaliu - Încărcare optimă/ridicată
                    procentAcoperire > 0f -> Color(0xFF2E7D32)   // Verde - Acoperit lejer în timpul schimburilor
                    else -> Color(0xFF9E9E9E)
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Acoperire: ${String.format(Locale.getDefault(), "%.1f", oreNecesar)}h / ${oreDisponibile.toInt()}h",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (procentAcoperire > 100f) Color(0xFFD32F2F) else Color(0xFF37474F)
                        )
                        Text(
                            text = "${procentAcoperire.toInt()}%",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            color = culoareAcoperire
                        )
                    }
                    Spacer(modifier = Modifier.height(1.dp))
                    LinearProgressIndicator(
                        progress = { (procentAcoperire / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp),
                        color = culoareAcoperire,
                        trackColor = Color(0xFFECEFF1)
                    )
                }

                // --- 3. ORE LUCRATE DE LA ULTIMA MENTENANȚĂ ---
                RandMentenanta(utilaj = utilaj, ore = oreMentenanta, activ = !modReadOnly, poateReseta = areDreptMentenanta, onClick = onMentenanta)
            }
        }
    }

    if (descriereDeschisa) {
        AlertDialog(
            onDismissRequest = { descriereDeschisa = false },
            title = { Text(utilaj.nume.ifBlank { utilaj.cod }, fontWeight = FontWeight.Bold) },
            text = { Text(utilaj.descriere, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { descriereDeschisa = false }) { Text("Închide") } }
        )
    }
}

@Composable
private fun CampDescriereUtilaj(valoare: String, onSchimba: (String) -> Unit) {
    OutlinedTextField(
        value = valoare,
        onValueChange = onSchimba,
        label = { Text("Descriere utilaj") },
        supportingText = { Text("Pe card apare cât încape; textul complet se deschide din iconița de informații.") },
        modifier = Modifier.fillMaxWidth(),
        minLines = 2,
        maxLines = 5
    )
}

// ================= DIALOGURI PENTRU CONFIGURARE PARAMETRICĂ =================
@Composable
fun DialogAdaugareUtilaj(
    fazeDisponibile: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (UtilajModel) -> Unit
) {
    var nume by remember { mutableStateOf("") }
    var cod by remember { mutableStateOf("") }
    var descriere by remember { mutableStateOf("") }
    var posXText by remember { mutableStateOf("150") }
    var posYText by remember { mutableStateOf("150") }
    var latimeText by remember { mutableStateOf("170") }
    var inaltimeText by remember { mutableStateOf("110") }
    var atelierSelectat by remember { mutableStateOf("Atelier0") }
    var fazeSelectate by remember { mutableStateOf<List<String>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adăugare Utilaj / Post de Lucru", fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedTextField(
                        value = nume,
                        onValueChange = { nume = it },
                        label = { Text("Denumire Utilaj (ex: CNC Freză 5 Axe)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item {
                    OutlinedTextField(
                        value = cod,
                        onValueChange = { cod = it },
                        label = { Text("Cod / Simbol (ex: CNC-01)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                item { CampDescriereUtilaj(descriere) { descriere = it } }
                item {
                    Text("Poziționare Parametrică & Dimensiuni (px/unități):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = posXText,
                            onValueChange = { posXText = it },
                            label = { Text("Coord X") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = posYText,
                            onValueChange = { posYText = it },
                            label = { Text("Coord Y") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = latimeText,
                            onValueChange = { latimeText = it },
                            label = { Text("Lățime") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        OutlinedTextField(
                            value = inaltimeText,
                            onValueChange = { inaltimeText = it },
                            label = { Text("Înălțime") },
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }
                item {
                    Text("Sector / Atelier:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    SelectorSector(atelierSelectat) { atelierSelectat = it }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nume.isNotBlank()) {
                        val idUtilaj = "utilaj_${System.currentTimeMillis()}"
                        onConfirm(
                            UtilajModel(
                                id = idUtilaj,
                                nume = nume.trim(),
                                cod = if (cod.isNotBlank()) cod.trim() else "UTL",
                                descriere = descriere.trim(),
                                posX = posXText.toFloatOrNull() ?: 100f,
                                posY = posYText.toFloatOrNull() ?: 100f,
                                latime = latimeText.toFloatOrNull() ?: 170f,
                                inaltime = inaltimeText.toFloatOrNull() ?: 110f,
                                atelier = atelierSelectat,
                                fazeAsociate = fazeSelectate
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
            ) {
                Text("Adaugă")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Anulează") }
        }
    )
}

@Composable
fun DialogEditareParametrica(
    utilaj: UtilajModel,
    onDismiss: () -> Unit,
    onConfirm: (UtilajModel) -> Unit
) {
    val context = LocalContext.current
    var nume by remember { mutableStateOf(utilaj.nume) }
    var cod by remember { mutableStateOf(utilaj.cod) }
    var descriere by remember { mutableStateOf(utilaj.descriere) }
    var posXText by remember { mutableStateOf(utilaj.posX.roundToInt().toString()) }
    var posYText by remember { mutableStateOf(utilaj.posY.roundToInt().toString()) }
    var latimeText by remember { mutableStateOf(utilaj.latime.roundToInt().toString()) }
    var inaltimeText by remember { mutableStateOf(utilaj.inaltime.roundToInt().toString()) }
    var schimburiVal by remember { mutableStateOf(utilaj.numarSchimburi.toString()) }
    var oreVal by remember { mutableStateOf(utilaj.orePerSchimb.toString()) }
    var atelierSelectatLocal by remember { mutableStateOf(utilaj.atelier) }
    var imagineBase64 by remember { mutableStateOf(utilaj.imagineBase64) }

    // Image picker launcher
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            imagineBase64 = comprimaImagineInBase64(context, uri)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Poziționare Parametrică & Dimensiuni", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nume,
                    onValueChange = { nume = it },
                    label = { Text("Nume Utilaj") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cod,
                    onValueChange = { cod = it },
                    label = { Text("Cod / Simbol") },
                    modifier = Modifier.fillMaxWidth()
                )
                CampDescriereUtilaj(descriere) { descriere = it }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = posXText,
                        onValueChange = { posXText = it },
                        label = { Text("Poziție X") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = posYText,
                        onValueChange = { posYText = it },
                        label = { Text("Poziție Y") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = latimeText,
                        onValueChange = { latimeText = it },
                        label = { Text("Lățime (W)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = inaltimeText,
                        onValueChange = { inaltimeText = it },
                        label = { Text("Înălțime (H)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Parametri Capacitate de Lucru:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00695C))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = schimburiVal,
                        onValueChange = { schimburiVal = it },
                        label = { Text("Nr. Schimburi (1-3)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = oreVal,
                        onValueChange = { oreVal = it },
                        label = { Text("Ore / Schimb (h)") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Sector / Atelier Asociat Utilajului:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00695C))

                SelectorSector(atelierSelectatLocal) { atelierSelectatLocal = it }

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text("Imagine Utilaj:", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00695C))

                // Image preview and picker
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .border(
                            width = 1.5.dp,
                            color = Color(0xFFB0BEC5),
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { imagePickerLauncher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (imagineBase64.isNotBlank()) {
                        val bitmap = decodeBase64ToBitmap(imagineBase64)
                        if (bitmap != null) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Imagine utilaj",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color.Gray, modifier = Modifier.size(32.dp))
                                Text("Eroare la încărcare", fontSize = 10.sp, color = Color.Gray)
                            }
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, tint = Color(0xFF90A4AE), modifier = Modifier.size(32.dp))
                            Text("Apasă pentru a adăuga imagine", fontSize = 10.sp, color = Color(0xFF90A4AE))
                        }
                    }
                }

                if (imagineBase64.isNotBlank()) {
                    OutlinedButton(
                        onClick = { imagineBase64 = "" },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Șterge imagine", fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        utilaj.copy(
                            nume = nume.trim(),
                            cod = cod.trim(),
                            descriere = descriere.trim(),
                            posX = posXText.toFloatOrNull() ?: utilaj.posX,
                            posY = posYText.toFloatOrNull() ?: utilaj.posY,
                            latime = latimeText.toFloatOrNull() ?: utilaj.latime,
                            inaltime = inaltimeText.toFloatOrNull() ?: utilaj.inaltime,
                            numarSchimburi = (schimburiVal.toIntOrNull() ?: utilaj.numarSchimburi).coerceIn(1, 3),
                            orePerSchimb = (oreVal.toFloatOrNull() ?: utilaj.orePerSchimb).coerceAtLeast(1f),
                            atelier = atelierSelectatLocal,
                            imagineBase64 = imagineBase64
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
            ) {
                Text("Salvează")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Anulează") }
        }
    )
}

@Composable
fun DialogGestionareFazeUtilaj(
    utilaj: UtilajModel,
    toateFazeleBOM: List<String>,
    toateRepereleBOM: List<Pair<String, String>>,
    infoRepere: Map<String, InfoReper>,
    conexiuniExistente: List<ConexiuneFlux>,
    toateUtilajele: List<UtilajModel>,
    onDismiss: () -> Unit,
    onSalveazaFazeSiPiese: (List<String>, List<String>, Map<String, Int>, Map<String, List<FazaPiesa>>) -> Unit,
    onStergeConexiune: (String) -> Unit
) {
    val fazeCurente = remember { mutableStateListOf<String>().apply { addAll(utilaj.fazeAsociate) } }
    val pieseCurente = remember { mutableStateListOf<String>().apply { addAll(utilaj.pieseAsociate) } }
    val durateMap = remember { mutableStateMapOf<String, Int>().apply { putAll(utilaj.durateOperareSecunde) } }
    val fazePiese = remember { mutableStateMapOf<String, List<FazaPiesa>>().apply { putAll(utilaj.fazePiese) } }

    var textFazaNoua by remember { mutableStateOf("") }
    var reperSelectatNou by remember { mutableStateOf("") }
    var durataSecundeInput by remember { mutableStateOf("60") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("⚙️ Configurare Faze, Piese & Timpi: ${utilaj.nume}", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // --- SECȚIUNEA 1: PIESE / REPERE ASOCIATE ---
                item {
                    Text("🧩 Asociază Piesă + Timp ciclu (secunde):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00695C))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        var dropReperExp by remember { mutableStateOf(false) }
                        val reperSelectat = infoRepere[reperSelectatNou]

                        OutlinedButton(onClick = { dropReperExp = true }, modifier = Modifier.weight(1.4f)) {
                            Column {
                                Text(reperSelectat?.denumire ?: "Alege Piesă", fontSize = 11.5.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (!reperSelectat?.produse.isNullOrEmpty()) {
                                    Text(reperSelectat!!.produse, fontSize = 10.sp, lineHeight = 12.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        DropdownMenu(expanded = dropReperExp, onDismissRequest = { dropReperExp = false }) {
                            toateRepereleBOM.forEach { (rId, rDen) ->
                                DropdownMenuItem(
                                    text = {
                                        Column {
                                            Text(infoRepere[rId]?.denumire ?: rDen, fontWeight = FontWeight.Medium)
                                            Text(infoRepere[rId]?.produse.orEmpty(), fontSize = 12.sp, color = Color.Gray)
                                        }
                                    },
                                    onClick = { reperSelectatNou = rId; dropReperExp = false }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = durataSecundeInput,
                            onValueChange = { durataSecundeInput = it },
                            label = { Text("Sec") },
                            modifier = Modifier.weight(0.7f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                if (reperSelectatNou.isNotBlank()) {
                                    if (!pieseCurente.contains(reperSelectatNou)) {
                                        pieseCurente.add(reperSelectatNou)
                                    }
                                    val sec = durataSecundeInput.toIntOrNull() ?: 60
                                    // La o piesă cu faze, timpul rămâne suma fazelor
                                    if (fazePiese[reperSelectatNou].isNullOrEmpty()) durateMap[reperSelectatNou] = sec
                                    reperSelectatNou = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C)),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("+")
                        }
                    }
                }

                item {
                    if (pieseCurente.isNotEmpty()) {
                        Text("Piese atașate utilajului (${pieseCurente.size}):", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            pieseCurente.forEach { rId -> key(rId) {
                                val info = infoRepere[rId] ?: InfoReper(rId, "nu mai apare în nicio rețetă")
                                val sec = durateMap[rId] ?: 0
                                val faze = fazePiese[rId].orEmpty()
                                Surface(
                                    color = Color(0xFFE8F5E9),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("🧩 ${info.denumire}", fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                                            if (info.produse.isNotEmpty()) Text(info.produse, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, color = Color(0xFF455A64))
                                            Text((if (faze.isEmpty()) "Timp ciclu" else "Total faze") + ": $sec sec/buc (${String.format(Locale.getDefault(), "%.1f", sec / 60f)} min)", fontSize = 9.5.sp, color = Color(0xFF2E7D32))
                                        }

                                        // Câmp de editare rapidă a duratei (secunde)
                                        if (faze.isEmpty()) {
                                        var editSecundeText by remember(sec) { mutableStateOf(sec.toString()) }
                                        OutlinedTextField(
                                            value = editSecundeText,
                                            onValueChange = {
                                                editSecundeText = it
                                                val nSec = it.toIntOrNull()
                                                if (nSec != null && nSec >= 0) {
                                                    durateMap[rId] = nSec
                                                }
                                            },
                                            label = { Text("Sec", fontSize = 10.sp) },
                                            modifier = Modifier.width(82.dp),
                                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true
                                        )

                                        }
                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(onClick = { pieseCurente.remove(rId); durateMap.remove(rId); fazePiese.remove(rId) }, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Șterge piesă", tint = Color.Red, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                    SectiuneFazePiesa(
                                        faze = faze,
                                        secundePiesa = sec,
                                        fazeCunoscute = toateFazeleBOM,
                                        onSchimba = { noi ->
                                            fazePiese[rId] = noi
                                            // Timpul piesei pe utilaj este suma fazelor; fără faze rămâne ultimul timp
                                            if (noi.isNotEmpty()) durateMap[rId] = noi.sumOf { it.secunde }
                                        }
                                    )
                                    }
                                }
                            } }
                        }
                    } else {
                        Text("Nicio piesă atașată direct.", fontSize = 10.sp, color = Color.Gray)
                    }
                }

                // --- SECȚIUNEA 2: FAZE ASOCIATE ---
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text("⚙️ Asociază Fază + Timp ciclu (secunde):", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF00695C))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        var dropExp by remember { mutableStateOf(false) }
                        OutlinedButton(onClick = { dropExp = true }, modifier = Modifier.weight(1.4f)) {
                            Text(if (textFazaNoua.isEmpty()) "Alege Fază" else textFazaNoua, fontSize = 10.5.sp, maxLines = 1)
                        }
                        DropdownMenu(expanded = dropExp, onDismissRequest = { dropExp = false }) {
                            toateFazeleBOM.forEach { fz ->
                                DropdownMenuItem(text = { Text(fz) }, onClick = { textFazaNoua = fz; dropExp = false })
                            }
                        }
                        OutlinedTextField(
                            value = durataSecundeInput,
                            onValueChange = { durataSecundeInput = it },
                            label = { Text("Sec") },
                            modifier = Modifier.weight(0.7f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true
                        )
                        Button(
                            onClick = {
                                if (textFazaNoua.isNotBlank()) {
                                    val fzTrim = textFazaNoua.trim()
                                    if (!fazeCurente.contains(fzTrim)) {
                                        fazeCurente.add(fzTrim)
                                    }
                                    val sec = durataSecundeInput.toIntOrNull() ?: 60
                                    durateMap[fzTrim] = sec
                                    textFazaNoua = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C)),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("+")
                        }
                    }
                }

                item {
                    Text("Fazele curente ale acestui utilaj:", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    if (fazeCurente.isEmpty()) {
                        Text("Nu are încă faze atașate.", fontSize = 10.sp, color = Color.Gray)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            fazeCurente.forEach { fz ->
                                val sec = durateMap[fz] ?: 0
                                Surface(
                                    color = Color(0xFFE0F2F1),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("✔️ $fz", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                            Text("Timp ciclu: $sec sec/buc (${String.format(Locale.getDefault(), "%.1f", sec / 60f)} min)", fontSize = 9.5.sp, color = Color(0xFF004D40))
                                        }

                                        // Câmp de editare rapidă a duratei (secunde)
                                        var editSecundeText by remember(sec) { mutableStateOf(sec.toString()) }
                                        OutlinedTextField(
                                            value = editSecundeText,
                                            onValueChange = {
                                                editSecundeText = it
                                                val nSec = it.toIntOrNull()
                                                if (nSec != null && nSec >= 0) {
                                                    durateMap[fz] = nSec
                                                }
                                            },
                                            label = { Text("Sec", fontSize = 10.sp) },
                                            modifier = Modifier.width(82.dp),
                                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true
                                        )

                                        Spacer(modifier = Modifier.width(4.dp))
                                        IconButton(onClick = { fazeCurente.remove(fz); durateMap.remove(fz) }, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Default.Close, contentDescription = "Șterge", tint = Color.Red, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // --- SECȚIUNEA 3: CONEXIUNI FLUX ---
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Conexiuni de transfer flux (Linii către alte utilaje):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    if (conexiuniExistente.isEmpty()) {
                        Text("Nu există conexiuni active pentru acest utilaj.", fontSize = 11.sp, color = Color.Gray)
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            conexiuniExistente.forEach { conn ->
                                val uDest = toateUtilajele.find { it.id == conn.toUtilajId }
                                val uSrc = toateUtilajele.find { it.id == conn.fromUtilajId }
                                val esteIesire = conn.fromUtilajId == utilaj.id
                                val labelText = if (esteIesire) "Ieșire către: ${uDest?.nume ?: "Utilaj"}" else "Intrare de la: ${uSrc?.nume ?: "Utilaj"}"

                                Surface(
                                    color = Color(0xFFF1F3F5),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(labelText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            if (conn.fazaNume.isNotEmpty()) {
                                                Text("Faza: ${conn.fazaNume}", fontSize = 10.sp, color = Color(0xFF00796B))
                                            }
                                        }
                                        IconButton(onClick = { onStergeConexiune(conn.id) }, modifier = Modifier.size(24.dp)) {
                                            Icon(Icons.Default.Delete, contentDescription = "Șterge conexiune", tint = Color.Red, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val listaFazeFinale = fazeCurente.map { it.trim() }.filter { it.isNotEmpty() }
                    val listaPieseFinale = pieseCurente.map { it.trim() }.filter { it.isNotEmpty() }
                    onSalveazaFazeSiPiese(listaFazeFinale, listaPieseFinale, durateMap.toMap(), fazePiese.filter { (id, faze) -> id in listaPieseFinale && faze.isNotEmpty() })
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
            ) {
                Text("Salvează Modificările")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Închide") }
        }
    )
}

// ================= COMPONENTĂ VIZUALĂ: CONTAINER ATELIER =================
@Composable
fun AtelierContainerView(
    atelier: AtelierModel,
    modReadOnly: Boolean,
    onPozitieSchimbata: (Float, Float) -> Unit,
    onEdit: () -> Unit,
    onSterge: () -> Unit
) {
    Box(
        modifier = Modifier
            .asezatPeHarta(atelier.id, atelier.posX, atelier.posY, atelier.latime, atelier.inaltime, sePoateMuta = !modReadOnly, onMutat = onPozitieSchimbata)
    ) {
        Card(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 2.dp,
                    color = Color(0xFF00695C),
                    shape = RoundedCornerShape(12.dp)
                ),
            colors = CardDefaults.cardColors(containerColor = Color(atelier.culoareHex)),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Header atelier
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = atelier.nume,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color(0xFF004D40)
                    )
                    if (!modReadOnly) {
                        Row {
                            IconButton(onClick = onEdit, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF00695C), modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = onSterge, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Default.Delete, contentDescription = "Șterge", tint = Color(0xFFC62828), modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                // Label central
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "🏭 ${atelier.nume}",
                        fontSize = 24.sp,
                        color = Color(0xFF00695C).copy(alpha = 0.3f),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// ================= DIALOG PENTRU ADĂUGARE/EDITARE ATELIER =================
@Composable
fun DialogAdaugaAtelier(
    atelier: AtelierModel?,
    onDismiss: () -> Unit,
    onConfirm: (AtelierModel) -> Unit
) {
    var nume by remember { mutableStateOf(atelier?.nume ?: "") }
    var posXText by remember { mutableStateOf(atelier?.posX?.roundToInt()?.toString() ?: "50") }
    var posYText by remember { mutableStateOf(atelier?.posY?.roundToInt()?.toString() ?: "50") }
    var latimeText by remember { mutableStateOf(atelier?.latime?.roundToInt()?.toString() ?: "400") }
    var inaltimeText by remember { mutableStateOf(atelier?.inaltime?.roundToInt()?.toString() ?: "300") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (atelier == null) "Adăugare Atelier" else "Editare Atelier", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = nume,
                    onValueChange = { nume = it },
                    label = { Text("Nume Atelier (ex: Atelier Frezare)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Text("Poziționare & Dimensiuni:", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = posXText,
                        onValueChange = { posXText = it },
                        label = { Text("Coord X") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = posYText,
                        onValueChange = { posYText = it },
                        label = { Text("Coord Y") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = latimeText,
                        onValueChange = { latimeText = it },
                        label = { Text("Lățime") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = inaltimeText,
                        onValueChange = { inaltimeText = it },
                        label = { Text("Înălțime") },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (nume.isNotBlank()) {
                        val idAtelier = atelier?.id ?: "atelier_${System.currentTimeMillis()}"
                        onConfirm(
                            AtelierModel(
                                id = idAtelier,
                                nume = nume.trim(),
                                posX = posXText.toFloatOrNull() ?: 50f,
                                posY = posYText.toFloatOrNull() ?: 50f,
                                latime = latimeText.toFloatOrNull() ?: 400f,
                                inaltime = inaltimeText.toFloatOrNull() ?: 300f
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00695C))
            ) {
                Text(if (atelier == null) "Adaugă" else "Salvează")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) { Text("Anulează") }
        }
    )
}
