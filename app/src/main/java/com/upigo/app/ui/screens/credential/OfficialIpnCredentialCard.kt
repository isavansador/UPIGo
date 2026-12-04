package com.upigo.app.ui.screens.credential

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.LastPage
import androidx.compose.material.icons.outlined.FirstPage
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upigo.app.R
import com.upigo.app.domain.model.StudentCredential
import com.upigo.app.ui.components.InstitutionalCrest
import com.upigo.app.ui.theme.UpigoSpacing
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val OfficialIpnGuinda = Color(0xFF6B183E)
private val OfficialIpnCrimson = Color(0xFF8B1528)
private val OfficialUpiicsaGreen = Color(0xFF008752)
private val OfficialUpiicsaYellow = Color(0xFFF2D024)
private val OfficialCardTextDark = Color(0xFF141416)

private val TornCampusBottomShape = GenericShape { size, _ ->
    val w = size.width
    val h = size.height
    moveTo(0f, 0f)
    lineTo(w, 0f)
    lineTo(w, h * 0.78f)
    lineTo(w * 0.94f, h * 0.83f)
    lineTo(w * 0.87f, h * 0.77f)
    lineTo(w * 0.80f, h * 0.86f)
    lineTo(w * 0.72f, h * 0.79f)
    lineTo(w * 0.64f, h * 0.90f)
    lineTo(w * 0.56f, h * 0.82f)
    lineTo(w * 0.48f, h * 0.92f)
    lineTo(w * 0.40f, h * 0.85f)
    lineTo(w * 0.30f, h * 0.95f)
    lineTo(w * 0.21f, h * 0.88f)
    lineTo(w * 0.12f, h * 0.97f)
    lineTo(w * 0.05f, h * 0.90f)
    lineTo(0f, h * 0.96f)
    close()
}

@Composable
fun OfficialIpnCredentialCard(
    data: CredentialUiData,
    onToggleFlip: () -> Unit,
    onSelectPage: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (data.isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "official_ipn_card_flip"
    )
    val avatarBitmap by rememberLocalImageBitmap(data.credential.avatarLocalPath)
    val frontScanBitmap by rememberLocalImageBitmap(data.credential.credentialFrontLocalPath)
    val backScanBitmap by rememberLocalImageBitmap(data.credential.credentialBackLocalPath)

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(UpigoSpacing.md)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                }
                .clickable(onClick = onToggleFlip)
        ) {
            if (rotation <= 90f) {
                OfficialCredentialFrontFace(
                    credential = data.credential,
                    avatarBitmap = avatarBitmap
                )
            } else {
                Box(modifier = Modifier.graphicsLayer { rotationY = 180f }) {
                    OfficialCredentialBackFace(
                        credential = data.credential,
                        qrBitmap = data.qrBitmap,
                        barcodeBitmap = data.barcodeBitmap
                    )
                }
            }
        }

        // Official 1/2 - 2/2 bottom pagination control bar matching reference UI
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = UpigoSpacing.md, vertical = UpigoSpacing.xs),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { onSelectPage(false) },
                    enabled = data.isFlipped,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.Outlined.FirstPage, contentDescription = "Ir al frente 1/2")
                }
                IconButton(
                    onClick = { onSelectPage(false) },
                    enabled = data.isFlipped,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Cara anterior"
                    )
                }
                IconButton(
                    onClick = { onSelectPage(true) },
                    enabled = !data.isFlipped,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Cara siguiente"
                    )
                }
                IconButton(
                    onClick = { onSelectPage(true) },
                    enabled = !data.isFlipped,
                    modifier = Modifier.defaultMinSize(
                        minWidth = UpigoSpacing.minTouchTarget,
                        minHeight = UpigoSpacing.minTouchTarget
                    )
                ) {
                    Icon(Icons.AutoMirrored.Outlined.LastPage, contentDescription = "Ir al reverso 2/2")
                }
            }
        }

        if (frontScanBitmap != null || backScanBitmap != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(UpigoSpacing.sm)
            ) {
                frontScanBitmap?.let { img ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = img,
                            contentDescription = "Captura física frente",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Text(
                            text = "Frente digitalizado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                backScanBitmap?.let { img ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Image(
                            bitmap = img,
                            contentDescription = "Captura física reverso",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                        Text(
                            text = "Reverso digitalizado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfficialCredentialFrontFace(
    credential: StudentCredential,
    avatarBitmap: ImageBitmap?
) {
    val isIpnInstitution = credential.institution.contains("IPN", ignoreCase = true) ||
        credential.institution.contains("UPIICSA", ignoreCase = true)
    val isUpiicsa = credential.institution.contains("UPIICSA", ignoreCase = true)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, Color(0xFFD0D4DC)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F7FA))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 520.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFAFBFD),
                            Color(0xFFF1F3F7),
                            Color(0xFFE3E6ED)
                        )
                    )
                )
        ) {
            // Subtle background gears in header + IPN watermark grid in body
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawGearSilhouette(
                    center = Offset(w * 0.24f, h * 0.08f),
                    outerR = w * 0.16f,
                    color = Color(0xFF9EA4B0).copy(alpha = 0.16f)
                )
                drawGearSilhouette(
                    center = Offset(w * 0.56f, h * 0.04f),
                    outerR = w * 0.14f,
                    color = Color(0xFF9EA4B0).copy(alpha = 0.14f)
                )
                drawGearSilhouette(
                    center = Offset(w * 0.72f, h * 0.19f),
                    outerR = w * 0.12f,
                    color = Color(0xFF9EA4B0).copy(alpha = 0.12f)
                )
            }

            // Faint repeated "IPN" security watermark across lower silver body
            IpnWatermarkMatrix(
                label = if (isIpnInstitution) "IPN" else "EDU",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 200.dp)
                    .align(Alignment.BottomCenter)
            )

            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. Top Header (Classic Crest + Anniversary Badge + Title + Motto)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp, start = 14.dp, end = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isIpnInstitution) {
                            ClassicIpnCrest(modifier = Modifier.size(width = 52.dp, height = 56.dp))
                            IpnAnniversaryEmblem(modifier = Modifier.size(width = 76.dp, height = 54.dp))
                        } else {
                            InstitutionalCrest(
                                modifier = Modifier.size(50.dp),
                                institution = credential.institution,
                                isIpn = false
                            )
                            Spacer(modifier = Modifier.width(50.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = if (isIpnInstitution) {
                            "Instituto Politécnico Nacional"
                        } else {
                            credential.institution.ifBlank { "Institución Educativa" }
                        },
                        color = OfficialIpnGuinda,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isIpnInstitution) {
                            "“La Técnica al Servicio de la Patria”"
                        } else {
                            "Credencial Estudiantil Digital"
                        },
                        color = OfficialIpnGuinda,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Solid Guinda separator rule
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(OfficialIpnGuinda)
                )

                // 2. Campus Plaza Strip + Overlapping Photo & UPIICSA Emblem
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Torn-edge campus strip
                    Image(
                        painter = painterResource(id = R.drawable.bg_ipn_campus_strip),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(142.dp)
                            .clip(TornCampusBottomShape)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 16.dp, top = 56.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        // Rectangular 3:4 student ID portrait overlapping the torn strip
                        Box(
                            modifier = Modifier
                                .size(width = 112.dp, height = 142.dp)
                                .background(Color(0xFFDADEE6))
                                .border(1.dp, Color(0xFFB5BAC4)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarBitmap != null) {
                                Image(
                                    bitmap = avatarBitmap,
                                    contentDescription = "Fotografía del estudiante",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = Color(0xFF5A606D),
                                    modifier = Modifier.size(54.dp)
                                )
                            }
                        }

                        // Right-hand unit title + UPIICSA logo below the strip
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isUpiicsa) {
                                Text(
                                    text = "UPIICSA",
                                    color = OfficialIpnCrimson,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.6.sp
                                )
                                UpiicsaVectorLogo(modifier = Modifier.size(width = 96.dp, height = 74.dp))
                            } else {
                                val unitLabel = credential.institution
                                    .substringAfter("-", credential.institution)
                                    .trim()
                                    .ifBlank { "CAMPUS" }
                                    .uppercase()
                                Text(
                                    text = unitLabel,
                                    color = OfficialIpnCrimson,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                                InstitutionalCrest(
                                    modifier = Modifier.size(64.dp),
                                    institution = credential.institution,
                                    isIpn = isIpnInstitution
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // 3. Student Metadata Block (Boleta, Alumno, Programa Académico)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = credential.boleta.ifBlank { "SIN BOLETA" },
                        color = OfficialIpnCrimson,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    )

                    Text(
                        text = "Alumno:",
                        color = OfficialIpnCrimson,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = credential.fullName.ifBlank { "ESTUDIANTE UPIGO" }.uppercase(),
                        color = OfficialCardTextDark,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "Programa Académico:",
                        color = OfficialIpnCrimson,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = formatOfficialCareer(credential.career, isIpnInstitution),
                        color = OfficialCardTextDark,
                        fontSize = 14.5.sp,
                        lineHeight = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Floating "1/2" pill matching reference screenshot
            PageFractionPill(
                text = "1/2",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
            )
        }
    }
}

@Composable
private fun OfficialCredentialBackFace(
    credential: StudentCredential,
    qrBitmap: Bitmap?,
    barcodeBitmap: Bitmap?
) {
    val isIpnInstitution = credential.institution.contains("IPN", ignoreCase = true) ||
        credential.institution.contains("UPIICSA", ignoreCase = true)
    val grayscaleFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, Color(0xFFD0D4DC)),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF6F7FA))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 520.dp)
                .background(Color(0xFFF6F7FA))
        ) {
            // Top B&W campus strip
            Image(
                painter = painterResource(id = R.drawable.bg_ipn_campus_strip),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = grayscaleFilter,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .align(Alignment.TopCenter)
                    .alpha(0.68f)
                    .clip(TornCampusBottomShape)
            )

            // Halftone dots + soft gray sweeping wave matching reverse card
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                // Halftone dot columns on right & middle
                val cols = 18
                val rows = 26
                for (c in 0 until cols) {
                    for (r in 0 until rows) {
                        val nx = 0.25f + (c.toFloat() / cols) * 0.72f
                        val ny = 0.24f + (r.toFloat() / rows) * 0.62f
                        val wave = sin(nx * 5f + ny * 3f)
                        if (wave > -0.2f) {
                            val dotR = (1.1f + (wave + 0.2f) * 1.4f).dp.toPx()
                            drawCircle(
                                color = Color(0xFF7D8596).copy(alpha = 0.20f),
                                radius = dotR,
                                center = Offset(w * nx, h * ny)
                            )
                        }
                    }
                }

                // Bottom sweeping wave
                val wavePath = Path().apply {
                    moveTo(0f, h * 0.85f)
                    cubicTo(w * 0.35f, h * 0.94f, w * 0.70f, h * 0.72f, w, h * 0.62f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = wavePath,
                    color = Color(0xFFCFD6E2).copy(alpha = 0.55f)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 520.dp)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = credential.modality.ifBlank { "MODALIDAD ESCOLARIZADA" }.uppercase(),
                    color = OfficialIpnCrimson,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 4.dp)
                )

                // Left-aligned QR code box matching official layout
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, Color(0xFFE0E3EA))
                    ) {
                        Box(
                            modifier = Modifier
                                .size(134.dp)
                                .padding(6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Código QR de boleta ${credential.boleta}",
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = "QR",
                                    color = OfficialCardTextDark,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // Full-width horizontal Code 128 barcode
                if (barcodeBitmap != null) {
                    Image(
                        bitmap = barcodeBitmap.asImageBitmap(),
                        contentDescription = "Código de barras ${credential.boleta}",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(Color.White)
                            .padding(vertical = 2.dp)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = credential.boleta.ifBlank { "---" },
                            color = OfficialCardTextDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // CURP Section
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "CURP:",
                        color = OfficialIpnCrimson,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = credential.curp.ifBlank { "SIN CURP REGISTRADA" }.uppercase(),
                        color = OfficialCardTextDark,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp
                    )
                }

                // Calligraphic signature + official footer title
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    CalligraphicSignatureCanvas(modifier = Modifier.size(width = 168.dp, height = 50.dp))
                    Text(
                        text = if (isIpnInstitution) {
                            "Directora de Administración Escolar"
                        } else {
                            "Dirección de Administración Escolar"
                        },
                        color = OfficialCardTextDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (isIpnInstitution) {
                            "ING. Perla Xochitl Cervantes Orozco"
                        } else {
                            credential.institution.ifBlank { "Validación Estudiantil Digital" }
                        },
                        color = OfficialCardTextDark,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Floating "2/2" pill matching reference screenshot
            PageFractionPill(
                text = "2/2",
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 10.dp, end = 10.dp)
            )
        }
    }
}

@Composable
private fun PageFractionPill(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color(0xFF6B6E75).copy(alpha = 0.62f),
        shape = CircleShape
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun IpnWatermarkMatrix(
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .alpha(0.08f)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        repeat(7) { rowIdx ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                repeat(5) {
                    Text(
                        text = if (rowIdx % 2 == 0) "$label " else " $label",
                        color = Color(0xFF424752),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

/**
 * Classic IPN crest silhouette (stepped building + gear + shield) for the top-left of the card.
 */
@Composable
fun ClassicIpnCrest(
    modifier: Modifier = Modifier,
    tint: Color = OfficialIpnGuinda
) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val stroke = (w * 0.045f).coerceAtLeast(1.4f)

            // Outer gear wheel in lower half
            val gearCenter = Offset(w * 0.50f, h * 0.60f)
            drawGearSilhouette(
                center = gearCenter,
                outerR = w * 0.36f,
                color = tint.copy(alpha = 0.25f)
            )
            drawCircle(
                color = tint,
                radius = w * 0.32f,
                center = gearCenter,
                style = Stroke(width = stroke)
            )

            // Stepped polytechnic building silhouette
            val tower = Path().apply {
                moveTo(w * 0.24f, h * 0.72f)
                lineTo(w * 0.24f, h * 0.24f)
                lineTo(w * 0.36f, h * 0.24f)
                lineTo(w * 0.36f, h * 0.14f)
                lineTo(w * 0.45f, h * 0.14f)
                lineTo(w * 0.45f, h * 0.06f)
                lineTo(w * 0.55f, h * 0.06f)
                lineTo(w * 0.55f, h * 0.14f)
                lineTo(w * 0.64f, h * 0.14f)
                lineTo(w * 0.64f, h * 0.24f)
                lineTo(w * 0.76f, h * 0.24f)
                lineTo(w * 0.76f, h * 0.72f)
                close()
            }
            drawPath(
                path = tower,
                color = tint,
                style = Stroke(width = stroke, join = StrokeJoin.Round)
            )

            // Shield base line
            val shield = Path().apply {
                moveTo(w * 0.22f, h * 0.72f)
                lineTo(w * 0.78f, h * 0.72f)
                cubicTo(w * 0.76f, h * 0.88f, w * 0.60f, h * 0.94f, w * 0.50f, h * 0.97f)
                cubicTo(w * 0.40f, h * 0.94f, w * 0.24f, h * 0.88f, w * 0.22f, h * 0.72f)
                close()
            }
            drawPath(
                path = shield,
                color = tint,
                style = Stroke(width = stroke, join = StrokeJoin.Round)
            )
        }
        Text(
            text = "IPN",
            color = tint,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/**
 * Commemorative "88 IPN ANIVERSARIO" badge matching the top-right of the reference digital ID.
 */
@Composable
private fun IpnAnniversaryEmblem(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "8",
                color = Color(0xFF4A4D55),
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 27.sp
            )
            Text(
                text = "8",
                color = OfficialIpnGuinda,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 27.sp
            )
            Text(
                text = "IPN",
                color = OfficialIpnGuinda,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(bottom = 3.dp)
            )
        }
        Text(
            text = "ANIVERSARIO",
            color = Color(0xFF565A64),
            fontSize = 7.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp
        )
    }
}

/**
 * Official-inspired UPIICSA vector logo: segmented green/yellow spiral gear C-ring + "upiicsa" wordmark.
 */
@Composable
private fun UpiicsaVectorLogo(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Canvas(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.44f, h * 0.50f)
            val outerR = minOf(w, h) * 0.46f
            val innerR = outerR * 0.56f
            val segmentCount = 13

            // Segmented C-ring of alternating green & yellow trapezoids
            for (i in 0 until segmentCount) {
                val startDeg = 46f + (i * (268f / segmentCount))
                val sweepDeg = (268f / segmentCount) * 0.72f
                val rad1 = Math.toRadians(startDeg.toDouble())
                val rad2 = Math.toRadians((startDeg + sweepDeg).toDouble())

                val segPath = Path().apply {
                    moveTo(
                        center.x + (innerR * cos(rad1)).toFloat(),
                        center.y + (innerR * sin(rad1)).toFloat()
                    )
                    lineTo(
                        center.x + (outerR * cos(rad1)).toFloat(),
                        center.y + (outerR * sin(rad1)).toFloat()
                    )
                    lineTo(
                        center.x + (outerR * cos(rad2)).toFloat(),
                        center.y + (outerR * sin(rad2)).toFloat()
                    )
                    lineTo(
                        center.x + (innerR * cos(rad2)).toFloat(),
                        center.y + (innerR * sin(rad2)).toFloat()
                    )
                    close()
                }
                val fill = if (i % 2 == 0) OfficialUpiicsaGreen else OfficialUpiicsaYellow
                drawPath(path = segPath, color = fill)
                drawPath(
                    path = segPath,
                    color = OfficialUpiicsaGreen,
                    style = Stroke(width = 0.8.dp.toPx())
                )
            }

            // Right horizontal engineering bar / wing
            drawRect(
                color = OfficialUpiicsaGreen,
                topLeft = Offset(center.x + innerR * 0.25f, center.y - outerR * 0.14f),
                size = Size(outerR * 0.92f, outerR * 0.28f)
            )
            drawRect(
                color = OfficialUpiicsaYellow,
                topLeft = Offset(center.x + innerR * 0.55f, center.y - outerR * 0.06f),
                size = Size(outerR * 0.35f, outerR * 0.12f)
            )
        }
        Text(
            text = "UPIICSA",
            color = OfficialUpiicsaGreen,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
            lineHeight = 17.sp
        )
    }
}

internal fun formatOfficialCareer(rawCareer: String, isIpn: Boolean): String {
    val trimmed = rawCareer.trim()
    if (trimmed.isBlank()) {
        return if (isIpn) "INGENIERÍA EN INFORMÁTICA" else "PROGRAMA ACADÉMICO"
    }
    val upper = trimmed.uppercase()
    return when (upper) {
        "INGENIERIA EN INFORMATICA", "ING. EN INFORMATICA", "INGENIERÍA EN INFORMATICA" ->
            "INGENIERÍA EN INFORMÁTICA"
        "LICENCIATURA EN CIENCIAS DE LA INFORMATICA" ->
            "LICENCIATURA EN CIENCIAS DE LA INFORMÁTICA"
        "INGENIERIA INDUSTRIAL" ->
            "INGENIERÍA INDUSTRIAL"
        else -> upper
    }
}

@Composable
private fun CalligraphicSignatureCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sig = Path().apply {
            moveTo(w * 0.12f, h * 0.70f)
            cubicTo(w * 0.02f, h * 0.22f, w * 0.44f, h * 0.10f, w * 0.36f, h * 0.62f)
            cubicTo(w * 0.30f, h * 0.86f, w * 0.14f, h * 0.60f, w * 0.46f, h * 0.48f)
            cubicTo(w * 0.54f, h * 0.44f, w * 0.48f, h * 0.88f, w * 0.54f, h * 0.62f)
            cubicTo(w * 0.60f, h * 0.38f, w * 0.68f, h * 0.56f, w * 0.88f, h * 0.52f)
            moveTo(w * 0.06f, h * 0.54f)
            lineTo(w * 0.92f, h * 0.56f)
        }
        drawPath(
            path = sig,
            color = OfficialCardTextDark,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGearSilhouette(
    center: Offset,
    outerR: Float,
    color: Color
) {
    val rootR = outerR * 0.80f
    val teeth = 12
    val path = Path()
    val step = (2.0 * PI) / teeth
    for (i in 0 until teeth) {
        val base = i * step - PI / 2.0
        val a0 = base - step * 0.28
        val a1 = base - step * 0.16
        val a2 = base + step * 0.16
        val a3 = base + step * 0.28
        val p0 = Offset(center.x + (rootR * cos(a0)).toFloat(), center.y + (rootR * sin(a0)).toFloat())
        val p1 = Offset(center.x + (outerR * cos(a1)).toFloat(), center.y + (outerR * sin(a1)).toFloat())
        val p2 = Offset(center.x + (outerR * cos(a2)).toFloat(), center.y + (outerR * sin(a2)).toFloat())
        val p3 = Offset(center.x + (rootR * cos(a3)).toFloat(), center.y + (rootR * sin(a3)).toFloat())
        if (i == 0) path.moveTo(p0.x, p0.y) else path.lineTo(p0.x, p0.y)
        path.lineTo(p1.x, p1.y)
        path.lineTo(p2.x, p2.y)
        path.lineTo(p3.x, p3.y)
    }
    path.close()
    rotate(degrees = 15f, pivot = center) {
        drawPath(path = path, color = color)
    }
}
