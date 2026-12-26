package screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WebTutorialScreen(
    userData: Map<String, Any?>,
    onBackClick: () -> Unit
) {
    val numeUser = userData["nume"]?.toString() ?: userData["username"]?.toString() ?: "Utilizator"
    val functieUser = userData["functie"]?.toString() ?: "Operator"

    val sectiuniGhid = listOf(
        "1. Autentificare & Securitate" to "Fiecare utilizator are asociat un cod PIN de 4 cifre și drepturi specifice configurate de administrator. Nu partajați codul PIN.",
        "2. Dashboard & Analytics" to "Monitorizează stocurile pe faze și semnalează automat gâtuirile în producție (când stocul depășește 500 bucăți neprocesate).",
        "3. Gestiune Stocuri Piese" to "Oferă vizibilitate în timp real asupra pieselor din ateliere. Permite actualizarea imediată a cantităților fizice disponibile.",
        "4. Lansare & Planificare Comenzi" to "Lansarea comenzilor pentru modelele de scaune. Comenzile pot fi comutate între 'În Lucru' și 'Finalizat'.",
        "5. Nomenclator & Rețete BOM" to "Definește componentele (lemn, metal, tapițerie, accesorii) și cantitățile necesare pentru fiecare scaun fabricat.",
        "6. Raportare Producție pe Ateliere" to "Operatorii declară cantitățile conforme (OK) și eventualele rebuturi pe fiecare fază (Atelier 0 - 4), actualizând automat stocurile intermediare.",
        "7. Fișă Zilnică Operatori" to "Centralizează producția realizată per angajat, per schimb sau per sector de lucru.",
        "8. Gestiune Cerneluri (CMYK)" to "Înregistrează intrările de vopsele și consumurile zilnice la tipografie pentru Yellow, Magenta, Cyan și Black.",
        "9. Inventariere Depozit" to "Compară stocul scriptic (din sistem) cu cel faptic (numărat fizic) și generează procesul verbal de inventariere."
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8F9FA))
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Ghid de Utilizare & Instrucțiuni Sistem",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF212529)
                )
                Text(
                    text = "Utilizator: $numeUser ($functieUser)  •  Manual de operare al fabricii",
                    fontSize = 14.sp,
                    color = Color(0xFF5C636A)
                )
            }
            OutlinedButton(onClick = onBackClick) {
                Text("Înapoi")
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(sectiuniGhid) { (titlu, descriere) ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, ConturMeniu)
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(titlu, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(descriere, fontSize = 14.sp, color = Color(0xFF5C636A), lineHeight = 20.sp)
                    }
                }
            }
        }
    }
}
