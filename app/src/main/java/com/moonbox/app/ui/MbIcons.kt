package com.moonbox.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 閺堝牆灏?璺?閼奉亞绮崶鐐垼闂嗗棴绱?閻╅晲鎶€娴ｅ棔绗夐崥?閿涙岸顥撻弽鍏煎复鏉╂垵鐖剁憴?IM 閸ョ偓鐖ｉ敍灞肩稻鐠侯垰绶為崗銊╁劥閼奉亜鐣炬稊澶涚礆閵? * 24x24 viewport閿涘troke 缁炬寧鈧囶棑閺嶇》绱辨０婊嗗閻?Icon(tint=...) 閹貉冨煑閵? */
object MbIcons {

    private fun icon(name: String, build: ImageVector.Builder.() -> Unit): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply(build).build()

    private fun ImageVector.Builder.s(build: PathBuilder.() -> Unit) = path(
        stroke = SolidColor(Color.Black), strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
        fill = null, pathBuilder = build
    )

    private fun ImageVector.Builder.f(build: PathBuilder.() -> Unit) = path(
        fill = SolidColor(Color.Black), pathBuilder = build
    )

    /** 濞戝牊浼呴敍姘妇鐟欐帗鐨靛▔鈽呯礉鐏忔儳鍙嶉崷銊ヤ箯娑?*/
    val Chat: ImageVector = icon("mb_chat") {
        s {
            moveTo(4.5f, 5f); lineTo(19.5f, 5f)
            curveTo(20.33f, 5f, 21f, 5.67f, 21f, 6.5f)
            lineTo(21f, 15.5f); curveTo(21f, 16.33f, 20.33f, 17f, 19.5f, 17f)
            lineTo(9f, 17f); lineTo(5.5f, 20f); lineTo(5.5f, 17f)
            lineTo(4.5f, 17f); curveTo(3.67f, 17f, 3f, 16.33f, 3f, 15.5f)
            lineTo(3f, 6.5f); curveTo(3f, 5.67f, 3.67f, 5f, 4.5f, 5f); close()
            moveTo(7.5f, 9.5f); lineTo(16.5f, 9.5f)
            moveTo(7.5f, 12.8f); lineTo(13f, 12.8f)
        }
    }

    /** 閸斻劍鈧緤绱扮純妤冩磸閿涘牐褰佃ぐ銏″瘹闁藉牞绱?*/
    val Compass: ImageVector = icon("mb_compass") {
        s {
            moveTo(12f, 3f)
            curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
            curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
            curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
            curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f); close()
            moveTo(15.5f, 8.5f); lineTo(13.2f, 13.2f); lineTo(8.5f, 15.5f); lineTo(10.8f, 10.8f); close()
        }
    }

    /** 閼辨梻閮存禍鐚寸窗娑撯偓婢堆傜鐏忓繋琚辨稉顏勩仈閼?*/
    val Contacts: ImageVector = icon("mb_contacts") {
        s {
            moveTo(9.5f, 10.5f)
            curveTo(11.3f, 10.5f, 12.7f, 9.06f, 12.7f, 7.3f)
            curveTo(12.7f, 5.54f, 11.3f, 4.1f, 9.5f, 4.1f)
            curveTo(7.7f, 4.1f, 6.3f, 5.54f, 6.3f, 7.3f)
            curveTo(6.3f, 9.06f, 7.7f, 10.5f, 9.5f, 10.5f); close()
            moveTo(3.8f, 19.4f)
            curveTo(3.8f, 16.6f, 6.3f, 14.6f, 9.5f, 14.6f)
            curveTo(12.7f, 14.6f, 15.2f, 16.6f, 15.2f, 19.4f)
            moveTo(16.2f, 10.8f)
            curveTo(17.55f, 10.8f, 18.65f, 9.7f, 18.65f, 8.35f)
            curveTo(18.65f, 7f, 17.55f, 5.9f, 16.2f, 5.9f)
            moveTo(15.8f, 14.9f)
            curveTo(18.1f, 15.2f, 19.9f, 16.9f, 19.9f, 19.4f)
        }
    }

    val Menu: ImageVector = icon("mb_menu") {
        s {
            moveTo(4f, 7f); lineTo(20f, 7f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 17f); lineTo(14f, 17f)
        }
    }

    val Person: ImageVector = icon("mb_person") {
        s {
            moveTo(12f, 11.3f)
            curveTo(13.93f, 11.3f, 15.5f, 9.73f, 15.5f, 7.8f)
            curveTo(15.5f, 5.87f, 13.93f, 4.3f, 12f, 4.3f)
            curveTo(10.07f, 4.3f, 8.5f, 5.87f, 8.5f, 7.8f)
            curveTo(8.5f, 9.73f, 10.07f, 11.3f, 12f, 11.3f); close()
            moveTo(4.8f, 19.6f)
            curveTo(4.8f, 16.3f, 8f, 14.2f, 12f, 14.2f)
            curveTo(16f, 14.2f, 19.2f, 16.3f, 19.2f, 19.6f)
        }
    }

    val Photo: ImageVector = icon("mb_photo") {
        s {
            moveTo(4.2f, 5f); lineTo(19.8f, 5f)
            curveTo(20.46f, 5f, 21f, 5.54f, 21f, 6.2f)
            lineTo(21f, 17.8f); curveTo(21f, 18.46f, 20.46f, 19f, 19.8f, 19f)
            lineTo(4.2f, 19f); curveTo(3.54f, 19f, 3f, 18.46f, 3f, 17.8f)
            lineTo(3f, 6.2f); curveTo(3f, 5.54f, 3.54f, 5f, 4.2f, 5f); close()
            moveTo(3f, 15.5f); lineTo(8.2f, 10.8f); lineTo(12.2f, 14.5f)
            lineTo(15.3f, 11.7f); lineTo(21f, 16.2f)
        }
    }

    val Star: ImageVector = icon("mb_star") {
        s {
            moveTo(12f, 4.2f); lineTo(14.35f, 9.1f); lineTo(19.7f, 9.75f)
            lineTo(15.8f, 13.5f); lineTo(16.85f, 18.8f); lineTo(12f, 16.15f)
            lineTo(7.15f, 18.8f); lineTo(8.2f, 13.5f); lineTo(4.3f, 9.75f); lineTo(9.65f, 9.1f); close()
        }
    }

    val Folder: ImageVector = icon("mb_folder") {
        s {
            moveTo(3.6f, 6.8f); lineTo(9.2f, 6.8f); lineTo(11f, 8.9f); lineTo(20.4f, 8.9f)
            curveTo(20.95f, 8.9f, 21.4f, 9.35f, 21.4f, 9.9f)
            lineTo(21.4f, 18.2f); curveTo(21.4f, 18.75f, 20.95f, 19.2f, 20.4f, 19.2f)
            lineTo(3.6f, 19.2f); curveTo(3.05f, 19.2f, 2.6f, 18.75f, 2.6f, 18.2f)
            lineTo(2.6f, 7.8f); curveTo(2.6f, 7.25f, 3.05f, 6.8f, 3.6f, 6.8f); close()
        }
    }

    val Settings: ImageVector = icon("mb_settings") {
        s {
            moveTo(12f, 8.8f)
            curveTo(13.77f, 8.8f, 15.2f, 10.23f, 15.2f, 12f)
            curveTo(15.2f, 13.77f, 13.77f, 15.2f, 12f, 15.2f)
            curveTo(10.23f, 15.2f, 8.8f, 13.77f, 8.8f, 12f)
            curveTo(8.8f, 10.23f, 10.23f, 8.8f, 12f, 8.8f); close()
            moveTo(12f, 3.4f); lineTo(12f, 5.6f); moveTo(12f, 18.4f); lineTo(12f, 20.6f)
            moveTo(20.6f, 12f); lineTo(18.4f, 12f); moveTo(5.6f, 12f); lineTo(3.4f, 12f)
            moveTo(18.1f, 5.9f); lineTo(16.55f, 7.45f); moveTo(7.45f, 16.55f); lineTo(5.9f, 18.1f)
            moveTo(18.1f, 18.1f); lineTo(16.55f, 16.55f); moveTo(7.45f, 7.45f); lineTo(5.9f, 5.9f)
        }
    }

    val ChevronRight: ImageVector = icon("mb_chevron") {
        s { moveTo(9.5f, 6f); lineTo(15f, 12f); lineTo(9.5f, 18f) }
    }

    val ArrowBack: ImageVector = icon("mb_back") {
        s { moveTo(19f, 12f); lineTo(5.5f, 12f); moveTo(11f, 5.5f); lineTo(4.5f, 12f); lineTo(11f, 18.5f) }
    }

    val Send: ImageVector = icon("mb_send") {
        s {
            moveTo(4.5f, 11.2f); lineTo(20f, 4.5f); lineTo(14.5f, 20.1f); lineTo(11.5f, 14f); close()
            moveTo(11.5f, 14f); lineTo(20f, 4.5f)
        }
    }

    /** 閸旂姴褰块敍鍫濆礁娑撳﹨顫楅敍?*/
    val Plus: ImageVector = icon("mb_plus") {
        s { moveTo(12f, 5f); lineTo(12f, 19f); moveTo(5f, 12f); lineTo(19f, 12f) }
    }

    /** 閹兼粎鍌?*/
    val Search: ImageVector = icon("mb_search") {
        s {
            moveTo(11f, 4f)
            curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
            curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
            curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
            curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f); close()
            moveTo(16.2f, 16.2f); lineTo(20f, 20f)
        }
    }

    /** 閸欐垼鎹ｇ紘銈堜喊 / 濞ｈ濮為幋鎰喅 */
    val GroupAdd: ImageVector = icon("mb_groupadd") {
        s {
            moveTo(9f, 10.3f)
            curveTo(10.7f, 10.3f, 12f, 8.98f, 12f, 7.3f)
            curveTo(12f, 5.62f, 10.7f, 4.3f, 9f, 4.3f)
            curveTo(7.3f, 4.3f, 6f, 5.62f, 6f, 7.3f)
            curveTo(6f, 8.98f, 7.3f, 10.3f, 9f, 10.3f); close()
            moveTo(3.6f, 19.2f)
            curveTo(3.6f, 16.5f, 6f, 14.5f, 9f, 14.5f)
            curveTo(12f, 14.5f, 14.4f, 16.5f, 14.4f, 19.2f)
            moveTo(18f, 7.5f); lineTo(18f, 12.5f); moveTo(15.5f, 10f); lineTo(20.5f, 10f)
        }
    }

    /** 閺囨潙顦块敍鍫滅瑏閻愮櫢绱?*/
    val More: ImageVector = icon("mb_more") {
        f { moveTo(5f, 12f); curveTo(5f, 10.9f, 5.9f, 10f, 7f, 10f); curveTo(8.1f, 10f, 9f, 10.9f, 9f, 12f); curveTo(9f, 13.1f, 8.1f, 14f, 7f, 14f); curveTo(5.9f, 14f, 5f, 13.1f, 5f, 12f); close() }
        f { moveTo(10f, 12f); curveTo(10f, 10.9f, 10.9f, 10f, 12f, 10f); curveTo(13.1f, 10f, 14f, 10.9f, 14f, 12f); curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f); curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f); close() }
        f { moveTo(15f, 12f); curveTo(15f, 10.9f, 15.9f, 10f, 17f, 10f); curveTo(18.1f, 10f, 19f, 10.9f, 19f, 12f); curveTo(19f, 13.1f, 18.1f, 14f, 17f, 14f); curveTo(15.9f, 14f, 15f, 13.1f, 15f, 12f); close() }
    }

    val Check: ImageVector = icon("mb_check") {
        s { moveTo(5f, 12.5f); lineTo(10f, 17.5f); lineTo(19f, 6.5f) }
    }

    /** 閻愮绂愰敍鍫濈妇閿?*/
    val Heart: ImageVector = icon("mb_heart") {
        s {
            moveTo(12f, 20f)
            curveTo(12f, 20f, 3.5f, 14.5f, 3.5f, 8.8f)
            curveTo(3.5f, 6.2f, 5.5f, 4.5f, 7.8f, 4.5f)
            curveTo(9.6f, 4.5f, 11.1f, 5.7f, 12f, 7f)
            curveTo(12.9f, 5.7f, 14.4f, 4.5f, 16.2f, 4.5f)
            curveTo(18.5f, 4.5f, 20.5f, 6.2f, 20.5f, 8.8f)
            curveTo(20.5f, 14.5f, 12f, 20f, 12f, 20f); close()
        }
    }

    /** 鐠囧嫯顔?*/
    val Comment: ImageVector = icon("mb_comment") {
        s {
            moveTo(5f, 5.5f); lineTo(19f, 5.5f)
            curveTo(19.83f, 5.5f, 20.5f, 6.17f, 20.5f, 7f)
            lineTo(20.5f, 15f); curveTo(20.5f, 15.83f, 19.83f, 16.5f, 19f, 16.5f)
            lineTo(9f, 16.5f); lineTo(5.5f, 19.5f); lineTo(5.5f, 16.5f)
            curveTo(4.67f, 16.5f, 4f, 15.83f, 4f, 15f); lineTo(4f, 7f)
            curveTo(4f, 6.17f, 4.67f, 5.5f, 5f, 5.5f); close()
        }
    }

    /** 缂傛牞绶?/ 閸欐垵绔?*/
    val Pencil: ImageVector = icon("mb_pencil") {
        s {
            moveTo(4f, 20f); lineTo(4.8f, 16f); lineTo(16.2f, 4.6f)
            curveTo(16.9f, 3.9f, 18f, 3.9f, 18.7f, 4.6f); lineTo(19.4f, 5.3f)
            curveTo(20.1f, 6f, 20.1f, 7.1f, 19.4f, 7.8f)
            lineTo(8f, 19.2f); close()
            moveTo(14.5f, 6.3f); lineTo(17.7f, 9.5f)
        }
    }

    /** 閻╁憡婧€ */
    val Camera: ImageVector = icon("mb_camera") {
        s {
            moveTo(4f, 8f); lineTo(7f, 8f); lineTo(8.5f, 5.8f); lineTo(15.5f, 5.8f); lineTo(17f, 8f); lineTo(20f, 8f)
            curveTo(20.55f, 8f, 21f, 8.45f, 21f, 9f); lineTo(21f, 17.5f)
            curveTo(21f, 18.05f, 20.55f, 18.5f, 20f, 18.5f); lineTo(4f, 18.5f)
            curveTo(3.45f, 18.5f, 3f, 18.05f, 3f, 17.5f); lineTo(3f, 9f)
            curveTo(3f, 8.45f, 3.45f, 8f, 4f, 8f); close()
            moveTo(12f, 10.5f)
            curveTo(13.66f, 10.5f, 15f, 11.84f, 15f, 13.5f)
            curveTo(15f, 15.16f, 13.66f, 16.5f, 12f, 16.5f)
            curveTo(10.34f, 16.5f, 9f, 15.16f, 9f, 13.5f)
            curveTo(9f, 11.84f, 10.34f, 10.5f, 12f, 10.5f); close()
        }
    }

    val Bell: ImageVector = icon("mb_bell") {
        s {
            moveTo(12f, 4f)
            curveTo(9.2f, 4f, 7f, 6.2f, 7f, 9f); lineTo(7f, 13f)
            lineTo(5.5f, 16f); lineTo(18.5f, 16f); lineTo(17f, 13f)
            lineTo(17f, 9f); curveTo(17f, 6.2f, 14.8f, 4f, 12f, 4f); close()
            moveTo(10f, 18.5f)
            curveTo(10.3f, 19.4f, 11f, 20f, 12f, 20f)
            curveTo(13f, 20f, 13.7f, 19.4f, 14f, 18.5f)
        }
    }

    val Lock: ImageVector = icon("mb_lock") {
        s {
            moveTo(5.5f, 10.5f); lineTo(18.5f, 10.5f)
            curveTo(19.05f, 10.5f, 19.5f, 10.95f, 19.5f, 11.5f)
            lineTo(19.5f, 19f); curveTo(19.5f, 19.55f, 19.05f, 20f, 18.5f, 20f)
            lineTo(5.5f, 20f); curveTo(4.95f, 20f, 4.5f, 19.55f, 4.5f, 19f)
            lineTo(4.5f, 11.5f); curveTo(4.5f, 10.95f, 4.95f, 10.5f, 5.5f, 10.5f); close()
            moveTo(7.5f, 10.5f); lineTo(7.5f, 8f)
            curveTo(7.5f, 5.5f, 9.5f, 3.5f, 12f, 3.5f)
            curveTo(14.5f, 3.5f, 16.5f, 5.5f, 16.5f, 8f); lineTo(16.5f, 10.5f)
        }
    }

    val Trash: ImageVector = icon("mb_trash") {
        s {
            moveTo(4.5f, 7f); lineTo(19.5f, 7f)
            moveTo(9f, 7f); lineTo(9f, 4.5f); lineTo(15f, 4.5f); lineTo(15f, 7f)
            moveTo(6.5f, 7f); lineTo(7.5f, 20f); lineTo(16.5f, 20f); lineTo(17.5f, 7f)
            moveTo(10.5f, 10.5f); lineTo(10.5f, 16.5f); moveTo(13.5f, 10.5f); lineTo(13.5f, 16.5f)
        }
    }

    val Moon: ImageVector = icon("mb_moon") {
        s {
            moveTo(20f, 14.2f)
            curveTo(18.7f, 15.1f, 17.1f, 15.6f, 15.4f, 15.6f)
            curveTo(11f, 15.6f, 7.4f, 12f, 7.4f, 7.6f)
            curveTo(7.4f, 6.9f, 7.5f, 6.2f, 7.6f, 5.5f)
            curveTo(4.8f, 6.9f, 2.9f, 9.8f, 2.9f, 13.1f)
            curveTo(2.9f, 17.7f, 6.6f, 21.4f, 11.2f, 21.4f)
            curveTo(14.9f, 21.4f, 18.1f, 19.1f, 19.3f, 15.9f); close()
        }
    }

    val Sun: ImageVector = icon("mb_sun") {
        s {
            moveTo(12f, 8f)
            curveTo(14.21f, 8f, 16f, 9.79f, 16f, 12f)
            curveTo(16f, 14.21f, 14.21f, 16f, 12f, 16f)
            curveTo(9.79f, 16f, 8f, 14.21f, 8f, 12f)
            curveTo(8f, 9.79f, 9.79f, 8f, 12f, 8f); close()
            moveTo(12f, 2.5f); lineTo(12f, 4.7f); moveTo(12f, 19.3f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(4.7f, 12f); moveTo(19.3f, 12f); lineTo(21.5f, 12f)
            moveTo(5.2f, 5.2f); lineTo(6.8f, 6.8f); moveTo(17.2f, 17.2f); lineTo(18.8f, 18.8f)
            moveTo(18.8f, 5.2f); lineTo(17.2f, 6.8f); moveTo(6.8f, 17.2f); lineTo(5.2f, 18.8f)
        }
    }

    val Doc: ImageVector = icon("mb_doc") {
        s {
            moveTo(7f, 3.5f); lineTo(14f, 3.5f); lineTo(18f, 7.5f); lineTo(18f, 20.5f)
            curveTo(18f, 21.05f, 17.55f, 21.5f, 17f, 21.5f)
            lineTo(7f, 21.5f); curveTo(6.45f, 21.5f, 6f, 21.05f, 6f, 20.5f)
            lineTo(6f, 4.5f); curveTo(6f, 3.95f, 6.45f, 3.5f, 7f, 3.5f); close()
            moveTo(14f, 3.5f); lineTo(14f, 7.5f); lineTo(18f, 7.5f)
            moveTo(9f, 13f); lineTo(15f, 13f); moveTo(9f, 16f); lineTo(15f, 16f)
        }
    }

    /** 娴滃瞼娣惍?*/
    val QrCode: ImageVector = icon("mb_qr") {
        s {
            moveTo(4f, 4f); lineTo(9f, 4f); lineTo(9f, 9f); lineTo(4f, 9f); close()
            moveTo(15f, 4f); lineTo(20f, 4f); lineTo(20f, 9f); lineTo(15f, 9f); close()
            moveTo(4f, 15f); lineTo(9f, 15f); lineTo(9f, 20f); lineTo(4f, 20f); close()
            moveTo(15f, 15f); lineTo(15f, 20f); moveTo(20f, 15f); lineTo(20f, 20f)
        }
    }

    /** 娴ｅ秶鐤?*/
    val Location: ImageVector = icon("mb_loc") {
        s {
            moveTo(12f, 21f)
            curveTo(12f, 21f, 5f, 14.5f, 5f, 9.5f)
            curveTo(5f, 5.6f, 8.1f, 3f, 12f, 3f)
            curveTo(15.9f, 3f, 19f, 5.6f, 19f, 9.5f)
            curveTo(19f, 14.5f, 12f, 21f, 12f, 21f); close()
            moveTo(12f, 7f)
            curveTo(13.38f, 7f, 14.5f, 8.12f, 14.5f, 9.5f)
            curveTo(14.5f, 10.88f, 13.38f, 12f, 12f, 12f)
            curveTo(10.62f, 12f, 9.5f, 10.88f, 9.5f, 9.5f)
            curveTo(9.5f, 8.12f, 10.62f, 7f, 12f, 7f); close()
        }
    }

    val Book: ImageVector = icon("mb_book") {
        s {
            moveTo(4f, 4.5f); lineTo(4f, 19f)
            curveTo(4f, 19f, 6.5f, 17.5f, 12f, 19f)
            curveTo(17.5f, 17.5f, 20f, 19f, 20f, 19f)
            lineTo(20f, 4.5f)
            curveTo(20f, 4.5f, 17.5f, 3f, 12f, 4.5f)
            curveTo(6.5f, 3f, 4f, 4.5f, 4f, 4.5f); close()
            moveTo(12f, 4.5f); lineTo(12f, 19f)
        }
    }
    /** 缂冾噣銆?*/
    val Pin: ImageVector = icon("mb_pin") {
        s {
            moveTo(9f, 4f); lineTo(15f, 4f)
            moveTo(12f, 4f); lineTo(12f, 11f)
            moveTo(8f, 11f); lineTo(16f, 11f); lineTo(16f, 14f); lineTo(8f, 14f); close()
            moveTo(12f, 14f); lineTo(12f, 20f)
        }
    }
    /** 闂呮劘妫岄敍鍫ユ４閻》绱?*/
    val EyeOff: ImageVector = icon("mb_eyeoff") {
        s {
            moveTo(4f, 12f)
            curveTo(6f, 8f, 9f, 6f, 12f, 6f)
            curveTo(15f, 6f, 18f, 8f, 20f, 12f)
            curveTo(18f, 16f, 15f, 18f, 12f, 18f)
            curveTo(9f, 18f, 6f, 16f, 4f, 12f); close()
            moveTo(12f, 9.5f)
            curveTo(13.38f, 9.5f, 14.5f, 10.62f, 14.5f, 12f)
            curveTo(14.5f, 13.38f, 13.38f, 14.5f, 12f, 14.5f)
            curveTo(10.62f, 14.5f, 9.5f, 13.38f, 9.5f, 12f)
            curveTo(9.5f, 10.62f, 10.62f, 9.5f, 12f, 9.5f); close()
            moveTo(4.5f, 4.5f); lineTo(19.5f, 19.5f)
        }
    }
    /** 瑜般垻濮搁崚鍥ㄥ床 */
    val Shape: ImageVector = icon("mb_shape") {
        s {
            moveTo(4f, 4f); lineTo(10f, 4f); lineTo(10f, 10f); lineTo(4f, 10f); close()
            moveTo(14f, 14f)
            curveTo(17.31f, 14f, 20f, 16.69f, 20f, 20f)
            curveTo(20f, 20f, 14f, 20f, 14f, 20f)
            curveTo(14f, 20f, 14f, 14f, 14f, 14f); close()
        }
    }
    /** 閸掔娀娅庨敍鍫濈€崷鐐€婂鍙夋箒 Trash閿?*/

    /** 骰子 */
    val Dice: ImageVector = icon("mb_dice") {
        s {
            moveTo(5f, 5f); lineTo(19f, 5f)
            curveTo(19.55f, 5f, 20f, 5.45f, 20f, 6f)
            lineTo(20f, 18f); curveTo(20f, 18.55f, 19.55f, 19f, 19f, 19f)
            lineTo(5f, 19f); curveTo(4.45f, 19f, 4f, 18.55f, 4f, 18f)
            lineTo(4f, 6f); curveTo(4f, 5.45f, 4.45f, 5f, 5f, 5f); close()
        }
        f { moveTo(8f, 8f); curveTo(8f, 7.45f, 8.45f, 7f, 9f, 7f); curveTo(9.55f, 7f, 10f, 7.45f, 10f, 8f); curveTo(10f, 8.55f, 9.55f, 9f, 9f, 9f); curveTo(8.45f, 9f, 8f, 8.55f, 8f, 8f); close() }
        f { moveTo(14f, 16f); curveTo(14f, 15.45f, 14.45f, 15f, 15f, 15f); curveTo(15.55f, 15f, 16f, 15.45f, 16f, 16f); curveTo(16f, 16.55f, 15.55f, 17f, 15f, 17f); curveTo(14.45f, 17f, 14f, 16.55f, 14f, 16f); close() }
        f { moveTo(11f, 11f); curveTo(11f, 10.45f, 11.45f, 10f, 12f, 10f); curveTo(12.55f, 10f, 13f, 10.45f, 13f, 11f); curveTo(13f, 11.55f, 12.55f, 12f, 12f, 12f); curveTo(11.45f, 12f, 11f, 11.55f, 11f, 11f); close() }
    }
    /** 语音 */
    val Mic: ImageVector = icon("mb_mic") {
        s {
            moveTo(12f, 4f)
            curveTo(13.1f, 4f, 14f, 4.9f, 14f, 6f)
            lineTo(14f, 12f); curveTo(14f, 13.1f, 13.1f, 14f, 12f, 14f)
            curveTo(10.9f, 14f, 10f, 13.1f, 10f, 12f)
            lineTo(10f, 6f); curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f); close()
            moveTo(5.5f, 11f); curveTo(5.5f, 15f, 8.4f, 17.5f, 12f, 17.5f)
            curveTo(15.6f, 17.5f, 18.5f, 15f, 18.5f, 11f)
            moveTo(12f, 17.5f); lineTo(12f, 21f)
        }
    }
    /** 复制 */
    val Copy: ImageVector = icon("mb_copy") {
        s {
            moveTo(8f, 8f); lineTo(19f, 8f); lineTo(19f, 20f); lineTo(8f, 20f); close()
            moveTo(8f, 8f); lineTo(5f, 8f); lineTo(5f, 4f); lineTo(16f, 4f); lineTo(16f, 8f)
        }
    }
    /** 引用 */
    val Quote: ImageVector = icon("mb_quote") {
        s {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(5f, 12f); lineTo(15f, 12f)
            moveTo(5f, 17f); lineTo(12f, 17f)
        }
    }
    /** 撤回（逆时针箭头） */
    val Undo: ImageVector = icon("mb_undo") {
        s {
            moveTo(9f, 6f); lineTo(4.5f, 10.5f); lineTo(9f, 15f)
            moveTo(4.5f, 10.5f); lineTo(14f, 10.5f)
            curveTo(17f, 10.5f, 19.5f, 13f, 19.5f, 16f)
            curveTo(19.5f, 17.2f, 19.1f, 18.3f, 18.4f, 19.2f)
        }
    }
    /** 重置（刷新） */
    val Refresh: ImageVector = icon("mb_refresh") {
        s {
            moveTo(19f, 12f)
            curveTo(19f, 15.87f, 15.87f, 19f, 12f, 19f)
            curveTo(8.13f, 19f, 5f, 15.87f, 5f, 12f)
            curveTo(5f, 8.13f, 8.13f, 5f, 12f, 5f)
            curveTo(14.5f, 5f, 16.7f, 6.3f, 18f, 8.3f)
            moveTo(18.5f, 4.5f); lineTo(18.5f, 8.8f); lineTo(14.2f, 8.8f)
        }
    }
    /** 关闭 x */
    val Close: ImageVector = icon("mb_close") {
        s { moveTo(6f, 6f); lineTo(18f, 18f); moveTo(18f, 6f); lineTo(6f, 18f) }
    }
    /** 图片（相册内）复用 Photo */
    /** 心形实心（点赞红） */
    val HeartFilled: ImageVector = icon("mb_heart_filled") {
        f {
            moveTo(12f, 20.2f)
            curveTo(12f, 20.2f, 3.3f, 14.6f, 3.3f, 8.7f)
            curveTo(3.3f, 6f, 5.4f, 4.2f, 7.8f, 4.2f)
            curveTo(9.7f, 4.2f, 11.2f, 5.5f, 12f, 6.9f)
            curveTo(12.8f, 5.5f, 14.3f, 4.2f, 16.2f, 4.2f)
            curveTo(18.6f, 4.2f, 20.7f, 6f, 20.7f, 8.7f)
            curveTo(20.7f, 14.6f, 12f, 20.2f, 12f, 20.2f); close()
        }
    }
}