package com.cobblespawnpool.util

/**
 * 宝可梦信息中文翻译工具
 */
object PokemonTranslator {

    // 属性翻译
    private val typeMap = mapOf(
        "normal" to "一般",
        "fire" to "火",
        "water" to "水",
        "electric" to "电",
        "grass" to "草",
        "ice" to "冰",
        "fighting" to "格斗",
        "poison" to "毒",
        "ground" to "地面",
        "flying" to "飞行",
        "psychic" to "超能力",
        "bug" to "虫",
        "rock" to "岩石",
        "ghost" to "幽灵",
        "dragon" to "龙",
        "dark" to "恶",
        "steel" to "钢",
        "fairy" to "妖精"
    )

    // 性格翻译
    private val natureMap = mapOf(
        "hardy" to "勤奋",
        "lonely" to "怕寂寞",
        "brave" to "勇敢",
        "adamant" to "固执",
        "naughty" to "顽皮",
        "bold" to "大胆",
        "docile" to "坦率",
        "relaxed" to "悠闲",
        "impish" to "淘气",
        "lax" to "乐天",
        "timid" to "胆小",
        "hasty" to "急躁",
        "serious" to "认真",
        "jolly" to "爽朗",
        "naive" to "天真",
        "modest" to "内敛",
        "mild" to "慢吞吞",
        "quiet" to "冷静",
        "bashful" to "害羞",
        "rash" to "马虎",
        "calm" to "温和",
        "gentle" to "温顺",
        "sassy" to "自大",
        "careful" to "慎重",
        "quirky" to "浮躁"
    )

    // 常见特性翻译
    private val abilityMap = mapOf(
        "overgrow" to "茂盛",
        "blaze" to "猛火",
        "torrent" to "激流",
        "shield_dust" to "鳞粉",
        "shed_skin" to "蜕皮",
        "compound_eyes" to "复眼",
        "swarm" to "虫之预感",
        "keen_eye" to "锐利目光",
        "intimidate" to "威吓",
        "run_away" to "逃跑",
        "static" to "静电",
        "sand_veil" to "沙隐",
        "poison_point" to "毒刺",
        "guts" to "毅力",
        "cute_charm" to "迷人之躯",
        "flash_fire" to "引火",
        "drought" to "日照",
        "drizzle" to "降雨",
        "sand_stream" to "扬沙",
        "snow_warning" to "降雪",
        "levitate" to "飘浮",
        "synchronize" to "同步",
        "trace" to "复制",
        "huge_power" to "大力士",
        "thick_fat" to "厚脂肪",
        "natural_cure" to "自然回复",
        "serene_grace" to "天恩",
        "swift_swim" to "悠游自如",
        "chlorophyll" to "叶绿素",
        "sturdy" to "结实",
        "damp" to "湿气",
        "adaptability" to "适应力",
        "skill_link" to "连续攻击",
        "inner_focus" to "精神力",
        "magic_guard" to "魔法防守",
        "prankster" to "恶作剧之心",
        "protean" to "变幻自如",
        "libero" to "自由者",
        "multiscale" to "多重鳞片",
        "moxie" to "自信过剩",
        "technician" to "技术高手",
        "iron_fist" to "铁拳",
        "speed_boost" to "加速",
        "hustle" to "活力",
        "sheer_force" to "强行",
        "contrary" to "唱反调",
        "defiant" to "不服输",
        "competitive" to "好胜",
        "regenerator" to "再生力",
        "battle_armor" to "战斗盔甲",
        "shell_armor" to "硬壳盔甲",
        "clear_body" to "恒净之躯",
        "white_smoke" to "白色烟雾",
        "marvel_scale" to "神奇鳞片",
        "immunity" to "免疫",
        "water_absorb" to "储水",
        "volt_absorb" to "蓄电",
        "rain_dish" to "雨盘",
        "ice_body" to "冰冻之躯",
        "solar_power" to "太阳之力",
        "pressure" to "压迫感",
        "unnerve" to "紧张感",
        "unaware" to "纯朴",
        "simple" to "单纯",
        "mold_breaker" to "破格",
        "teravolt" to "兆级电压",
        "turboblaze" to "涡轮火焰",
        "sand_rush" to "拨沙",
        "slush_rush" to "拨雪",
        "surge_surfer" to "冲浪之尾",
        "beast_boost" to "异兽提升",
        "disguise" to "画皮",
        "power_construct" to "群聚变形",
        "battle_bond" to "牵绊变身",
        "corrosion" to "腐蚀",
        "stamina" to "持久力",
        "water_bubble" to "水泡",
        "steelworker" to "钢能力者",
        "fluffy" to "毛茸茸",
        "neuroforce" to "脑核之力",
        "soul_heart" to "魂心",
        "tangling_hair" to "卷发",
        "receiver" to "接球手",
        "power_of_alchemy" to "化学之力",
        "electric_surge" to "电气制造者",
        "grassy_surge" to "青草制造者",
        "misty_surge" to "薄雾制造者",
        "psychic_surge" to "精神制造者",
        "shadow_shield" to "幻影防守",
        "prism_armor" to "棱镜装甲",
        "full_metal_body" to "金属防护",
        "poison_touch" to "毒手",
        "iron_barbs" to "铁刺",
        "rough_skin" to "粗糙皮肤",
        "effect_spore" to "孢子",
        "flame_body" to "火焰之躯",
        "magma_armor" to "熔岩铠甲",
        "pickup" to "捡拾",
        "honey_gather" to "采蜜",
        "illuminate" to "发光",
        "frisk" to "察觉",
        "forewarn" to "预知梦",
        "anticipation" to "危险预知",
        "download" to "下载",
        "analytic" to "分析",
        "infiltrator" to "穿透",
        "sniper" to "狙击手",
        "super_luck" to "超幸运",
        "magic_bounce" to "魔法镜",
        "overcoat" to "防尘",
        "justified" to "正义之心",
        "rattled" to "胆怯",
        "sap_sipper" to "食草",
        "storm_drain" to "引水",
        "lightning_rod" to "避雷针",
        "motor_drive" to "电气引擎",
        "dry_skin" to "干燥皮肤",
        "wonder_skin" to "奇迹皮肤",
        "wonder_guard" to "奇异守护",
        "arena_trap" to "沙穴",
        "shadow_tag" to "踩影",
        "magnet_pull" to "磁力",
        "truant" to "懒惰",
        "slow_start" to "慢启动",
        "stall" to "慢出",
        "vital_spirit" to "干劲",
        "insomnia" to "不眠",
        "anger_point" to "愤怒穴位",
        "defeatist" to "软弱",
        "weak_armor" to "碎裂铠甲",
        "multitypes" to "多属性",
        "rks_system" to "AR系统",
        "color_change" to "变色",
        "forecast" to "阴晴不定",
        "flower_gift" to "花之礼",
        "zen_mode" to "达摩模式",
        "shields_down" to "界限盾壳",
        "stance_change" to "战斗切换",
        "schooling" to "鱼群",
        "comatose" to "绝对睡眠",
        "dancer" to "舞者",
        "triage" to "先行治疗",
        "wimp_out" to "跃跃欲逃",
        "emergency_exit" to "危险回避",
        "stakeout" to "蹲守",
        "merciless" to "无情",
        "screencleaner" to "除障",
        "galvanize" to "电气皮肤",
        "queenly_majesty" to "女王的威严",
        "innards_out" to "飞出的内在物",
        "dazzling" to "鲜艳之躯",
        "long_reach" to "远隔",
        "liquid_voice" to "湿润之声",
        "tinted_lens" to "有色眼镜",
        "cursed_body" to "诅咒之躯",
        "aftermath" to "引爆",
        "harvest" to "收获",
        "moody" to "心情不定",
        "gluttony" to "贪吃鬼",
        "unburden" to "轻装",
        "early_bird" to "早起",
        "cloud_nine" to "无关天气",
        "air_lock" to "气闸",
        "snow_cloak" to "雪隐",
        "leaf_guard" to "叶子防守",
        "flower_veil" to "花幕",
        "oblivious" to "迟钝",
        "own_tempo" to "我行我素",
        "suction_cups" to "吸盘",
        "hyper_cutter" to "怪力钳",
        "soundproof" to "隔音",
        "no_guard" to "无防守",
        "stench" to "恶臭",
        "tangled_feet" to "蹒跚",
        "klutz" to "笨拙",
        "minus" to "负电",
        "plus" to "正电",
        "healer" to "治愈之心",
        "friend_guard" to "友情防守",
        "rain_dish" to "雨盘",
        "fur_coat" to "毛皮大衣",
        "aroma_veil" to "芳香幕",
        "sweet_veil" to "甜幕",
        "sticky_hold" to "黏着",
        "poison_heal" to "毒疗",
        "toxic_boost" to "毒暴走",
        "flare_boost" to "热暴走",
        "hydration" to "湿润之躯",
        "ice_scales" to "冰鳞粉",
        "sand_force" to "沙之力",
        "iron_fist" to "铁拳",
        "scrappy" to "胆量",
        "reckless" to "舍身",
        "rock_head" to "坚硬脑袋",
        "solid_rock" to "坚硬岩石",
        "filter" to "过滤",
        "heatproof" to "耐热",
        "water_compaction" to "遇水凝固",
        "steely_spirit" to "钢之意志",
        "propeller_tail" to "螺旋尾鳍",
        "stalwart" to "坚毅",
        "steam_engine" to "蒸汽机",
        "punk_rock" to "庞克摇滚",
        "ice_face" to "结冻头",
        "power_spot" to "能量点",
        "mimicry" to "拟态",
        "pastel_veil" to "柔彩幕",
        "hunger_switch" to "饱了又饿",
        "quick_draw" to "速击",
        "unseen_fist" to "无形拳",
        "curious_medicine" to "好奇心",
        "transistor" to "电晶体",
        "dragons_maw" to "龙颚",
        "chilling_neigh" to "苍白嘶鸣",
        "grim_neigh" to "漆黑嘶鸣",
        "as_one" to "人马一体",
        "liquid_ooze" to "黏液",
        "liquidooze" to "黏液",
        "water_veil" to "水幕",
        "waterveil" to "水幕",
        "swiftswim" to "悠游自如",
        "rain_dish" to "雨盘",
        "dazzling" to "鲜艳之躯",
        "mega_launcher" to "超级发射器",
        "sniper" to "狙击手",
        "poison_absorb" to "毒吸收",
        "stall" to "慢出",
        "cud_chew" to "反刍",
        "armor_tail" to "尾甲",
        "earth_eater" to "食土",
        "good_as_gold" to "黄金之躯",
        "wind_rider" to "乘风",
        "guard_dog" to "看门犬",
        "rocky_payload" to "搬岩",
        "sharpness" to "锋锐",
        "supreme_overlord" to "大将",
        "costar" to "同台共演",
        "toxic_debris" to "毒满地",
        "seed_sower" to "掉出种子",
        "thermal_exchange" to "热交换",
        "anger_shell" to "愤怒甲壳",
        "purifying_salt" to "洁净之盐",
        "well_baked_body" to "焦香之躯",
        "wind_power" to "风力发电",
        "electromorphosis" to "电力转换",
        "protosynthesis" to "古代活性",
        "quark_drive" to "夸克充能",
        "orichalcum_pulse" to "绯红脉动",
        "hadron_engine" to "强子引擎",
        "opportunist" to "跟风",
        "zero_to_hero" to "全能变身",
        "commander" to "发号施令",
        "mycelium_might" to "菌丝之力",
        "minds_eye" to "心眼",
        "embody_aspect" to "面影辉映",
        "supersweet_syrup" to "甘露之蜜",
        "hospitality" to "款待",
        "toxic_chain" to "毒锁链",
        "tera_shift" to "太晶变形",
        "tera_shell" to "太晶甲壳",
        "teraform_zero" to "归零化境",
        "poison_puppeteer" to "毒傀儡"
    )

    // 常见招式翻译
    private val moveMap = mapOf(
        "tackle" to "撞击", "scratch" to "抓", "pound" to "拍击",
        "growl" to "叫声", "leer" to "瞪眼", "tail_whip" to "摇尾巴",
        "ember" to "火花", "water_gun" to "水枪", "vine_whip" to "藤鞭",
        "thundershock" to "电击", "quick_attack" to "电光一闪",
        "bite" to "咬住", "razor_leaf" to "飞叶快刀", "flamethrower" to "喷射火焰",
        "surf" to "冲浪", "thunderbolt" to "十万伏特", "ice_beam" to "冰冻光线",
        "psychic" to "精神强念", "earthquake" to "地震", "fire_blast" to "大字爆炎",
        "hydro_pump" to "水炮", "blizzard" to "暴风雪", "thunder" to "打雷",
        "solar_beam" to "日光束", "hyper_beam" to "破坏光线",
        "fly" to "飞翔", "dig" to "挖洞", "toxic" to "剧毒",
        "double_team" to "影分身", "rest" to "睡觉", "substitute" to "替身",
        "protect" to "守住", "swagger" to "虚张声势", "attract" to "迷人",
        "return" to "报恩", "frustration" to "迁怒", "hidden_power" to "觉醒力量",
        "rain_dance" to "求雨", "sunny_day" to "大晴天", "hail" to "冰雹",
        "sandstorm" to "沙暴", "rock_slide" to "岩崩", "rock_tomb" to "岩石封锁",
        "aerial_ace" to "燕返", "brick_break" to "劈瓦", "bulk_up" to "健美",
        "calm_mind" to "冥想", "dragon_dance" to "龙之舞", "swords_dance" to "剑舞",
        "iron_tail" to "铁尾", "iron_head" to "铁头", "flash_cannon" to "加农光炮",
        "shadow_ball" to "暗影球", "shadow_claw" to "暗影爪",
        "dark_pulse" to "恶之波动", "crunch" to "咬碎", "night_slash" to "暗袭要害",
        "x_scissor" to "十字剪", "bug_buzz" to "虫鸣", "u_turn" to "急速折返",
        "close_combat" to "近身战", "aura_sphere" to "波导弹",
        "focus_blast" to "气合弹", "drain_punch" to "吸取拳",
        "stone_edge" to "尖石攻击", "power_gem" to "力量宝石",
        "energy_ball" to "能量球", "leaf_storm" to "飞叶风暴",
        "giga_drain" to "超级吸取", "seed_bomb" to "种子炸弹",
        "petal_dance" to "花瓣舞", "sleep_powder" to "催眠粉",
        "stun_spore" to "麻痹粉", "poison_powder" to "毒粉",
        "leech_seed" to "寄生种子", "synthesis" to "光合作用",
        "fire_punch" to "火焰拳", "ice_punch" to "冰冻拳",
        "thunder_punch" to "雷电拳", "aqua_tail" to "水流尾",
        "waterfall" to "攀瀑", "dive" to "潜水", "aqua_jet" to "水流喷射",
        "scald" to "热水", "bubble_beam" to "泡沫光线", "bubblebeam" to "泡沫光线",
        "water_pulse" to "水之波动", "waterpulse" to "水之波动",
        "screech" to "刺耳声", "supersonic" to "超音波",
        "confuse_ray" to "奇异之光", "will_o_wisp" to "鬼火",
        "thunder_wave" to "电磁波", "toxic_spikes" to "毒菱",
        "stealth_rock" to "隐形岩", "spikes" to "撒菱",
        "rapid_spin" to "高速旋转", "defog" to "清除浓雾",
        "roost" to "羽栖", "recover" to "自我再生", "wish" to "祈愿",
        "moonlight" to "月光", "morning_sun" to "晨光",
        "heal_bell" to "治愈铃声", "aromatherapy" to "芳香治疗",
        "volt_switch" to "伏特替换", "wild_charge" to "疯狂伏特",
        "discharge" to "放电", "spark" to "电光",
        "dragon_claw" to "龙爪", "dragon_pulse" to "龙之波动",
        "draco_meteor" to "流星群", "outrage" to "逆鳞",
        "play_rough" to "嬉闹", "dazzling_gleam" to "魔法闪耀",
        "moonblast" to "月亮之力", "fairy_wind" to "妖精之风",
        "brave_bird" to "勇鸟猛攻", "hurricane" to "暴风",
        "air_slash" to "空气斩", "acrobatics" to "杂技",
        "poison_jab" to "毒击", "sludge_bomb" to "污泥炸弹",
        "sludge_wave" to "污泥波", "cross_poison" to "十字毒刃",
        "zen_headbutt" to "意念头锤", "psyshock" to "精神冲击",
        "psycho_cut" to "精神利刃", "future_sight" to "预知未来",
        "body_slam" to "泰山压顶", "double_edge" to "舍身冲撞",
        "extreme_speed" to "神速", "fake_out" to "击掌奇袭",
        "sucker_punch" to "突袭", "knock_off" to "打落",
        "pursuit" to "追打", "foul_play" to "欺诈",
        "flare_blitz" to "闪焰冲锋", "fire_fang" to "火焰牙",
        "ice_fang" to "冰冻牙", "thunder_fang" to "雷电牙",
        "ice_shard" to "冰砾", "icicle_crash" to "冰柱坠击",
        "freeze_dry" to "冷冻干燥", "aurora_veil" to "极光幕",
        "light_screen" to "光墙", "reflect" to "反射壁",
        "trick_room" to "戏法空间", "tailwind" to "顺风",
        "sticky_web" to "黏黏网", "web" to "蛛网",
        "explosion" to "大爆炸", "self_destruct" to "自爆",
        "destiny_bond" to "同命", "perish_song" to "灭亡之歌",
        "whirlwind" to "吹飞", "roar" to "吼叫",
        "baton_pass" to "接棒", "teleport" to "瞬间移动",
        "encore" to "再来一次", "taunt" to "挑衅",
        "torment" to "无理取闹", "disable" to "定身法",
        "trick" to "戏法", "switcheroo" to "掉包",
        "leech_life" to "吸血", "mega_drain" to "超级吸取",
        "absorb" to "吸取", "strength_sap" to "吸取力量",
        "pain_split" to "分担痛楚", "curse" to "诅咒",
        "hex" to "祸不单行", "night_shade" to "黑夜魔影",
        "lick" to "舌舔", "astonish" to "惊吓",
        "phantom_force" to "潜灵奇袭", "poltergeist" to "灵骚",
        "meteor_mash" to "彗星拳", "bullet_punch" to "子弹拳",
        "gyro_ball" to "陀螺球", "heavy_slam" to "重磅冲撞",
        "steel_beam" to "铁蹄光线", "steel_wing" to "钢翼",
        "metal_claw" to "金属爪",
        "mud_shot" to "泥巴射击", "earth_power" to "大地之力",
        "scorching_sands" to "热沙大地", "bulldoze" to "重踏",
        "high_horsepower" to "十万马力", "stomping_tantrum" to "跺脚",
        "shell_smash" to "破壳", "coil" to "盘蜷",
        "nasty_plot" to "诡计", "agility" to "高速移动",
        "autotomize" to "身体轻量化", "quiver_dance" to "蝶舞",
        "shift_gear" to "换挡", "cotton_guard" to "棉花防守",
        "cosmic_power" to "宇宙力量", "iron_defense" to "铁壁",
        "acid_armor" to "溶化", "amnesia" to "瞬间失忆",
        "barrier" to "屏障", "stockpile" to "蓄力",
        "swallow" to "吞下", "spit_up" to "喷出",
        "belly_drum" to "腹鼓", "power_up_punch" to "增强拳",
        "work_up" to "自我激励", "howl" to "长嚎",
        "charm" to "撒娇", "baby_doll_eyes" to "圆瞳",
        "noble_roar" to "战吼", "scary_face" to "可怕面孔",
        "string_shot" to "吐丝", "cotton_spore" to "棉孢子",
        "electroweb" to "电网", "icy_wind" to "冰冻之风",
        "mud_slap" to "掷泥", "sand_attack" to "泼沙",
        "smokescreen" to "烟幕", "flash" to "闪光",
        "sweet_scent" to "甜甜香气", "odor_sleuth" to "气味侦测",
        "foresight" to "识破", "miracle_eye" to "奇迹之眼",
        "mean_look" to "黑色目光", "block" to "挡路",
        "spider_web" to "蛛网", "wrap" to "绑紧",
        "bind" to "紧束", "fire_spin" to "火焰旋涡",
        "whirlpool" to "潮旋", "clamp" to "贝壳夹击",
        "sand_tomb" to "流沙地狱", "magma_storm" to "熔岩风暴",
        "infestation" to "纠缠不休"
    )

    // 形态翻译
    private val formMap = mapOf(
        "normal" to "普通",
        "alolan" to "阿罗拉",
        "galarian" to "伽勒尔",
        "hisuian" to "洗翠",
        "paldean" to "帕底亚",
        "mega" to "超级进化",
        "gmax" to "超极巨化",
        "primal" to "原始回归",
        "origin" to "起源",
        "therian" to "灵兽",
        "incarnate" to "化身",
        "blade" to "剑形态",
        "shield" to "盾形态",
        "attack" to "攻击形态",
        "defense" to "防御形态",
        "speed" to "速度形态"
    )

    // 性别翻译
    private val genderMap = mapOf(
        "male" to "♂ 雄性",
        "female" to "♀ 雌性",
        "genderless" to "无性别",
        "MALE" to "♂ 雄性",
        "FEMALE" to "♀ 雌性",
        "GENDERLESS" to "无性别"
    )

    /**
     * 翻译属性名
     */
    fun translateType(type: String): String {
        return typeMap[type.lowercase().trim()] ?: type
    }

    /**
     * 翻译属性列表
     */
    fun translateTypes(types: List<String>): String {
        return types.joinToString(", ") { translateType(it) }
    }

    /**
     * 翻译性格名 (去除 cobblemon: 前缀)
     */
    fun translateNature(nature: String): String {
        val cleanName = nature.removePrefix("cobblemon:").lowercase().trim()
        return natureMap[cleanName] ?: cleanName
    }

    /**
     * 翻译特性名
     */
    fun translateAbility(ability: String): String {
        val cleanName = ability.removePrefix("cobblemon:").lowercase().trim()
            .replace("-", "_").replace(" ", "_")
        return abilityMap[cleanName] ?: ability.removePrefix("cobblemon:")
    }

    /**
     * 翻译性别
     */
    fun translateGender(gender: String): String {
        return genderMap[gender.trim()] ?: gender
    }

    /**
     * 翻译招式名
     */
    fun translateMove(move: String): String {
        val cleanName = move.removePrefix("cobblemon:").lowercase().trim()
            .replace("-", "_").replace(" ", "_")
        // 先查map
        moveMap[cleanName]?.let { return it }
        // 尝试去掉下划线匹配
        val noUnderscore = cleanName.replace("_", "")
        moveMap.entries.firstOrNull { it.key.replace("_", "") == noUnderscore }?.let { return it.value }
        // 回退: 格式化原名
        return move.removePrefix("cobblemon:")
            .replace("_", " ")
            .replaceFirstChar { it.uppercase() }
    }

    /**
     * 翻译形态名
     */
    fun translateForm(form: String): String {
        val cleanName = form.lowercase().trim()
        return formMap[cleanName] ?: form
    }

    // Cobblemon 语言文件缓存 (translation key -> 中文名)
    private var cobblemonLangCache: Map<String, String>? = null
    private var langLoadAttempted = false

    /**
     * 从 Cobblemon 的 zh_cn.json 语言文件加载翻译
     */
    private fun loadCobblemonLang(): Map<String, String> {
        if (cobblemonLangCache != null) return cobblemonLangCache!!
        if (langLoadAttempted) return emptyMap()
        langLoadAttempted = true

        try {
            // 从 classpath 读取 Cobblemon 的中文语言文件
            val paths = listOf(
                "assets/cobblemon/lang/zh_cn.json",
                "assets/cobblemon/lang/zh_CN.json"
            )
            for (path in paths) {
                val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
                    ?: PokemonTranslator::class.java.classLoader?.getResourceAsStream(path)
                if (stream != null) {
                    val json = stream.bufferedReader().use { it.readText() }
                    val map = mutableMapOf<String, String>()
                    // 简单的 JSON 解析 - 格式: "key": "value"
                    val regex = "\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"".toRegex()
                    regex.findAll(json).forEach { match ->
                        map[match.groupValues[1]] = match.groupValues[2]
                    }
                    cobblemonLangCache = map
                    return map
                }
            }

            // 备选: 尝试从 Cobblemon 类加载器获取
            try {
                val cobblemonClass = Class.forName("com.cobblemon.mod.common.Cobblemon")
                val classLoader = cobblemonClass.classLoader
                for (path in paths) {
                    val stream = classLoader?.getResourceAsStream(path)
                    if (stream != null) {
                        val json = stream.bufferedReader().use { it.readText() }
                        val map = mutableMapOf<String, String>()
                        val regex = "\"([^\"]+)\"\\s*:\\s*\"([^\"]+)\"".toRegex()
                        regex.findAll(json).forEach { match ->
                            map[match.groupValues[1]] = match.groupValues[2]
                        }
                        cobblemonLangCache = map
                        return map
                    }
                }
            } catch (_: Exception) { }
        } catch (_: Exception) { }

        cobblemonLangCache = emptyMap()
        return emptyMap()
    }

    /**
     * 从语言文件翻译指定 key
     */
    fun translateFromLang(key: String): String? {
        return loadCobblemonLang()[key]
    }

    /**
     * 尝试通过 Cobblemon 语言文件获取宝可梦中文名
     * 优先从 zh_cn.json 读取，其次使用反射
     */
    fun getTranslatedSpeciesName(speciesObj: Any?): String? {
        if (speciesObj == null) return null

        // 方式0: 从 Cobblemon zh_cn.json 语言文件获取
        try {
            val lang = loadCobblemonLang()
            if (lang.isNotEmpty()) {
                // 获取 species name 用于构建翻译 key
                val nameMethod = speciesObj.javaClass.methods.firstOrNull { it.name == "getName" && it.parameterCount == 0 }
                if (nameMethod != null) {
                    val englishName = nameMethod.invoke(speciesObj)?.toString()?.lowercase()
                    if (!englishName.isNullOrBlank()) {
                        // Cobblemon 翻译 key 格式: "cobblemon.species.<name>.name"
                        val key = "cobblemon.species.$englishName.name"
                        lang[key]?.let { return it }
                    }
                }
                // 也尝试用 resourceIdentifier
                val idMethod = speciesObj.javaClass.methods.firstOrNull { it.name == "getResourceIdentifier" }
                if (idMethod != null) {
                    val resId = idMethod.invoke(speciesObj)?.toString()
                    if (!resId.isNullOrBlank()) {
                        val cleanId = resId.removePrefix("cobblemon:").lowercase()
                        val key = "cobblemon.species.$cleanId.name"
                        lang[key]?.let { return it }
                    }
                }
            }
        } catch (_: Exception) { }

        // 方式1: getTranslatedName() -> MutableComponent -> getString()
        try {
            val method = speciesObj.javaClass.methods.firstOrNull { it.name == "getTranslatedName" && it.parameterCount == 0 }
            if (method != null) {
                val component = method.invoke(speciesObj)
                if (component != null) {
                    val str = component.javaClass.getMethod("getString").invoke(component)?.toString()
                    if (!str.isNullOrBlank()) return str
                }
            }
        } catch (_: Exception) { }

        // 方式2: displayName
        try {
            val method = speciesObj.javaClass.methods.firstOrNull { it.name == "getDisplayName" && it.parameterCount == 0 }
            if (method != null) {
                val component = method.invoke(speciesObj)
                if (component != null) {
                    val str = component.javaClass.getMethod("getString").invoke(component)?.toString()
                    if (!str.isNullOrBlank()) return str
                }
            }
        } catch (_: Exception) { }

        return null
    }

    /**
     * 翻译招式名 - 优先从语言文件获取
     */
    fun translateMoveFromLang(move: String): String {
        val cleanName = move.removePrefix("cobblemon:").lowercase().trim()
            .replace("-", "_").replace(" ", "_")
        // 先查语言文件
        val lang = loadCobblemonLang()
        if (lang.isNotEmpty()) {
            val key = "cobblemon.move.$cleanName"
            lang[key]?.let { return it }
        }
        // 回退到本地 map
        return translateMove(move)
    }

    /**
     * 翻译特性 - 优先从语言文件获取
     */
    fun translateAbilityFromLang(ability: String): String {
        val cleanName = ability.removePrefix("cobblemon:").lowercase().trim()
            .replace("-", "_").replace(" ", "_")
        val lang = loadCobblemonLang()
        if (lang.isNotEmpty()) {
            val key = "cobblemon.ability.$cleanName"
            lang[key]?.let { return it }
        }
        return translateAbility(ability)
    }
}
