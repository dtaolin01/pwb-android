package com.pwb.admin.ui.login

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pwb.admin.R
import com.pwb.admin.ui.theme.*

@Composable
fun LoginScreen(
    isLoading: Boolean = false,
    error: String? = null,
    onLogin: (identifier: String, password: String) -> Unit = { _, _ -> }
) {
    var phone by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var lihat by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PwbBgTop)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // ===== Area atas: foto truk + logo + tagline =====
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                // 1. Foto truk — difokuskan ke truk merah (sisi kanan foto)
                Image(
                    painter = painterResource(R.drawable.bg_truck),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(horizontalBias = HERO_FOCUS_X, verticalBias = 1f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = CARD_OVERLAP)          // foto masuk sedikit ke bawah kartu
                        .fillMaxWidth()
                        .fillMaxHeight(HERO_HEIGHT)
                )

                // 2. Gradasi: langit pudar di atas → foto jelas di bawah
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to PwbBgTop,
                                0.30f to PwbBgTop,
                                0.42f to PwbBgTop.copy(alpha = 0.75f),
                                0.55f to Color.Transparent
                            )
                        )
                )

                // 3. Logo + tagline
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 44.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.logo_pwb),   // TODO: logo PWB (biru)
                        contentDescription = "Logo PWB",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .width(210.dp)
                            .height(84.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Logistik Terpercaya,\nPengiriman Lebih Mudah",
                        color = PwbNavy,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp
                    )
                }
            }

            // ===== 4. Kartu form login =====
            Box(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(12.dp, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color.White, Color(0xFFF3F7FD))),
                            RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                        )
                        .padding(horizontal = 24.dp)
                        .padding(top = 28.dp, bottom = 110.dp)
                        .navigationBarsPadding()
                ) {
                    Text(
                        "Masuk sebagai Admin",
                        color = PwbNavy,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Pakai akun admin website (yang sudah disetujui)",
                        color = PwbTextSecondary,
                        fontSize = 15.sp
                    )
                    Spacer(Modifier.height(22.dp))

                    PwbTextField(
                        value = phone,
                        onValueChange = { phone = it.trim() },
                        placeholder = "Username atau email",
                        icon = Icons.Filled.Person,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )
                    Spacer(Modifier.height(16.dp))
                    PwbTextField(
                        value = pin,
                        onValueChange = { pin = it },
                        placeholder = "Password",
                        icon = Icons.Filled.Lock,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isPassword = !lihat,
                        trailing = {
                            IconButton(onClick = { lihat = !lihat }) {
                                Icon(if (lihat) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Lihat password", tint = PwbHint)
                            }
                        }
                    )
                    if (error != null) {
                        Spacer(Modifier.height(12.dp))
                        Text(error, color = PwbRed, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    Spacer(Modifier.height(22.dp))

                    Button(
                        onClick = { onLogin(phone.trim(), pin) },
                        enabled = !isLoading && phone.isNotBlank() && pin.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PwbNavy,
                            disabledContainerColor = PwbNavy.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                        } else {
                            Text("Masuk", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }

                // ===== 5. Efek garis pojok bawah =====
                CornerEffect(modifier = Modifier.align(Alignment.BottomEnd))
            }
        }

        // ===== Efek garis pojok atas (PNG yang sama, diputar 180°) =====
        CornerEffect(
            modifier = Modifier
                .align(Alignment.TopStart)
                .rotate(180f)
        )
    }
}

/* ---------- Pengaturan foto hero ----------
 * HERO_FOCUS_X : -1f = fokus kiri foto, 0f = tengah, 1f = kanan.
 *                0.85f → truk merah di tengah layar.
 * HERO_HEIGHT  : tinggi foto relatif terhadap area atas (0..1).
 *                Diperbesar = truk lebih besar/zoom in.
 * CARD_OVERLAP : seberapa jauh foto masuk ke bawah kartu login.
 */
private const val HERO_FOCUS_X = 0.85f
private const val HERO_HEIGHT = 0.80f
private val CARD_OVERLAP = 20.dp
private val PwbBgTop = Color(0xFFF2F6FC)

/**
 * Efek garis pojok. Satu PNG (effect_corner.png) dipakai untuk atas & bawah.
 * Ukuran PNG 596 x 786 → rasio dijaga dengan aspectRatio.
 * Ubah EFFECT_WIDTH untuk memperbesar / memperkecil efek.
 */
private val EFFECT_WIDTH = 95.dp

@Composable
private fun CornerEffect(modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(R.drawable.effect_corner),
        contentDescription = null,
        contentScale = ContentScale.FillBounds,
        modifier = modifier
            .width(EFFECT_WIDTH)
            .aspectRatio(596f / 786f)
    )
}

@Composable
private fun PwbTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    icon: ImageVector,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    isPassword: Boolean = false,
    trailing: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, color = PwbHint, fontSize = 16.sp) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = PwbNavy, modifier = Modifier.size(26.dp))
        },
        trailingIcon = trailing,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = keyboardOptions,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PwbBlue,
            unfocusedBorderColor = PwbFieldBorder,
            focusedContainerColor = Color.White,
            unfocusedContainerColor = Color.White,
            cursorColor = PwbNavy,
            focusedTextColor = PwbNavy,
            unfocusedTextColor = PwbNavy
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
    )
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginPreview() {
    LoginScreen()
}
