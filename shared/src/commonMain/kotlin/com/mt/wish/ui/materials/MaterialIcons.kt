package com.mt.wish.ui.materials

import com.mt.wish.resources.Res
import com.mt.wish.resources.talent_admonition
import com.mt.wish.resources.talent_ballad
import com.mt.wish.resources.talent_charity
import com.mt.wish.resources.talent_conflict
import com.mt.wish.resources.talent_contention
import com.mt.wish.resources.talent_diligence
import com.mt.wish.resources.talent_elegance
import com.mt.wish.resources.talent_elysium
import com.mt.wish.resources.talent_equity
import com.mt.wish.resources.talent_fortitude
import com.mt.wish.resources.talent_freedom
import com.mt.wish.resources.talent_glory
import com.mt.wish.resources.talent_gold
import com.mt.wish.resources.talent_ingenuity
import com.mt.wish.resources.talent_justice
import com.mt.wish.resources.talent_kindling
import com.mt.wish.resources.talent_light
import com.mt.wish.resources.talent_moonlight
import com.mt.wish.resources.talent_order
import com.mt.wish.resources.talent_praxis
import com.mt.wish.resources.talent_prosperity
import com.mt.wish.resources.talent_resistance
import com.mt.wish.resources.talent_transience
import com.mt.wish.resources.talent_vagrancy
import com.mt.wish.resources.weapon_aerosiderite
import com.mt.wish.resources.weapon_ancient_chord
import com.mt.wish.resources.weapon_artful_device
import com.mt.wish.resources.weapon_boreal_wolf
import com.mt.wish.resources.weapon_cellared_nectar
import com.mt.wish.resources.weapon_decarabian
import com.mt.wish.resources.weapon_dewdrop
import com.mt.wish.resources.weapon_distant_sea
import com.mt.wish.resources.weapon_elixir
import com.mt.wish.resources.weapon_far_north_scions
import com.mt.wish.resources.weapon_frost_emperor
import com.mt.wish.resources.weapon_gladiator
import com.mt.wish.resources.weapon_guyun
import com.mt.wish.resources.weapon_kijin_mask
import com.mt.wish.resources.weapon_long_night_flint
import com.mt.wish.resources.weapon_narukami
import com.mt.wish.resources.weapon_night_wind
import com.mt.wish.resources.weapon_oasis_garden
import com.mt.wish.resources.weapon_pale_star_army
import com.mt.wish.resources.weapon_pristine_sea
import com.mt.wish.resources.weapon_sacred_lord
import com.mt.wish.resources.weapon_sacrificial_heart
import com.mt.wish.resources.weapon_scorching_might
import com.mt.wish.resources.weapon_talisman
import org.jetbrains.compose.resources.DrawableResource

/** Bundled Genshin daily-material icons. */
fun materialIcon(tag: String): DrawableResource? = when (tag) {
    "talentAdmonition" -> Res.drawable.talent_admonition
    "talentBallad" -> Res.drawable.talent_ballad
    "talentCharity" -> Res.drawable.talent_charity
    "talentConflict" -> Res.drawable.talent_conflict
    "talentContention" -> Res.drawable.talent_contention
    "talentDiligence" -> Res.drawable.talent_diligence
    "talentElegance" -> Res.drawable.talent_elegance
    "talentElysium" -> Res.drawable.talent_elysium
    "talentEquity" -> Res.drawable.talent_equity
    "talentFortitude" -> Res.drawable.talent_fortitude
    "talentFreedom" -> Res.drawable.talent_freedom
    "talentGlory" -> Res.drawable.talent_glory
    "talentGold" -> Res.drawable.talent_gold
    "talentIngenuity" -> Res.drawable.talent_ingenuity
    "talentJustice" -> Res.drawable.talent_justice
    "talentKindling" -> Res.drawable.talent_kindling
    "talentLight" -> Res.drawable.talent_light
    "talentMoonlight" -> Res.drawable.talent_moonlight
    "talentOrder" -> Res.drawable.talent_order
    "talentPraxis" -> Res.drawable.talent_praxis
    "talentProsperity" -> Res.drawable.talent_prosperity
    "talentResistance" -> Res.drawable.talent_resistance
    "talentTransience" -> Res.drawable.talent_transience
    "talentVagrancy" -> Res.drawable.talent_vagrancy
    "weaponAerosiderite" -> Res.drawable.weapon_aerosiderite
    "weaponAncientChord" -> Res.drawable.weapon_ancient_chord
    "weaponArtfulDevice" -> Res.drawable.weapon_artful_device
    "weaponBorealWolf" -> Res.drawable.weapon_boreal_wolf
    "weaponCellaredNectar" -> Res.drawable.weapon_cellared_nectar
    "weaponDecarabian" -> Res.drawable.weapon_decarabian
    "weaponDewdrop" -> Res.drawable.weapon_dewdrop
    "weaponDistantSea" -> Res.drawable.weapon_distant_sea
    "weaponElixir" -> Res.drawable.weapon_elixir
    "weaponFarNorthScions" -> Res.drawable.weapon_far_north_scions
    "weaponFrostEmperor" -> Res.drawable.weapon_frost_emperor
    "weaponGladiator" -> Res.drawable.weapon_gladiator
    "weaponGuyun" -> Res.drawable.weapon_guyun
    "weaponKijinMask" -> Res.drawable.weapon_kijin_mask
    "weaponLongNightFlint" -> Res.drawable.weapon_long_night_flint
    "weaponNarukami" -> Res.drawable.weapon_narukami
    "weaponNightWind" -> Res.drawable.weapon_night_wind
    "weaponOasisGarden" -> Res.drawable.weapon_oasis_garden
    "weaponPaleStarArmy" -> Res.drawable.weapon_pale_star_army
    "weaponPristineSea" -> Res.drawable.weapon_pristine_sea
    "weaponSacredLord" -> Res.drawable.weapon_sacred_lord
    "weaponSacrificialHeart" -> Res.drawable.weapon_sacrificial_heart
    "weaponScorchingMight" -> Res.drawable.weapon_scorching_might
    "weaponTalisman" -> Res.drawable.weapon_talisman
    else -> null
}
