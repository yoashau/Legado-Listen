export type ColorMode = 'light' | 'dark';
export type ViewportId = '393x852' | '360x800' | '412x915';
export type PrimaryTab = 'bookshelf' | 'discover' | 'listen';

export interface ViewportSpec {
  id: ViewportId;
  label: string;
  width: number;
  height: number;
  tag: string;
}

export const VIEWPORTS: ViewportSpec[] = [
  { id: '393x852', label: '393 × 852', width: 393, height: 852, tag: '主流旗舰' },
  { id: '360x800', label: '360 × 800', width: 360, height: 800, tag: '紧凑小屏' },
  { id: '412x915', label: '412 × 915', width: 412, height: 915, tag: '大屏 Android' },
];

export interface VoiceAlternative {
  id: string;
  name: string;
  styleSummary: string;
  toneHz: number;
  cadence: number[];
}

export interface CastCharacter {
  id: string;
  name: string;
  aliases?: string;
  roleType: 'narrator' | 'ip' | 'original' | 'pending';
  roleLabel: string;
  voiceId: string;
  voiceName: string;
  voiceDesc: string;
  locked: boolean;
  toneHz: number;
  cadence: number[];
  alternatives: VoiceAlternative[];
}

export interface ChapterItem {
  index: number;
  title: string;
  durationSec: number;
  status: 'ready' | 'generating' | 'queued' | 'failed';
  genPercent?: number;
  generationScheduled?: boolean;
  wordCount: number;
  paragraphs?: string[];
  cues?: DialogueCue[];
}

export interface ChapterRange {
  start: number;
  end: number;
}

export interface DialogueCue {
  startSec: number;
  endSec: number;
  characterId: string;
  text: string;
}

export interface BookItem {
  id: string;
  title: string;
  author: string;
  sourceLabel: string;
  sourceType: 'source' | 'local-epub' | 'local-txt';
  coverTheme: {
    bgFrom: string;
    bgTo: string;
    accent: string;
    auraPrimary: string;
    auraSecondary: string;
    motif: 'mysteries' | 'teyvat' | 'space' | 'jiangnan' | 'changan' | 'dune';
  };
  currentChapterIndex: number;
  currentChapterTitle: string;
  totalChapters: number;
  readPercent: number;
  audioReadyChapters: number;
  hasMultiVoice: boolean;
  lastActiveText: string;
  chapters: ChapterItem[];
  cast: CastCharacter[];
  lastCastRange?: ChapterRange;
}

export const MOCK_BOOKS: BookItem[] = [
  {
    id: 'mysteries',
    title: '诡秘之主',
    author: '爱潜水的乌贼',
    sourceLabel: '起点书源',
    sourceType: 'source',
    coverTheme: {
      bgFrom: '#1C2B46',
      bgTo: '#3D2E2A',
      accent: '#D8B478',
      auraPrimary: '#2F4A78',
      auraSecondary: '#946E46',
      motif: 'mysteries',
    },
    currentChapterIndex: 42,
    currentChapterTitle: '第 42 章 · 灰雾之上的初次聚会',
    totalChapters: 213,
    readPercent: 24,
    audioReadyChapters: 30,
    hasMultiVoice: true,
    lastActiveText: '12 分钟前听到 02:18',
    lastCastRange: { start: 1, end: 42 },
    chapters: [
      { index: 40, title: '第 40 章 · 占卜俱乐部', durationSec: 342, status: 'ready', wordCount: 3120 },
      { index: 41, title: '第 41 章 · 神秘学的入门课', durationSec: 388, status: 'ready', wordCount: 3480 },
      {
        index: 42, title: '第 42 章 · 灰雾之上的初次聚会', durationSec: 416, status: 'ready', wordCount: 3760,
        cues: [
          { startSec: 0, endSec: 52, characterId: 'narrator', text: '无边无际的灰雾翻涌而起，古老斑驳的青铜长桌静静悬浮于巍峨宫殿中央。' },
          { startSec: 52, endSec: 118, characterId: 'klein', text: '“欢迎来到灰雾之上。既然各位已经响应了呼唤，不妨先为彼此取一个代号。”' },
          { startSec: 118, endSec: 186, characterId: 'audrey', text: '“太不可思议了……就像一场真正的神秘学沙龙！那我叫‘正义’，可以吗？”' },
          { startSec: 186, endSec: 256, characterId: 'alger', text: '“谨慎些，小姐。能够绕过七神教会建立这片空间的存在，绝不会只是普通的非凡者。”' },
          { startSec: 256, endSec: 332, characterId: 'klein', text: '“不必紧张，这里只是一场平等的尝试。你可以称呼我为——‘愚者’。”' },
          { startSec: 332, endSec: 416, characterId: 'narrator', text: '深红星辰在长桌尽头明灭不定，廷根市的夜风仿佛在这一刻静止了。' },
        ],
      },
      {
        index: 43, title: '第 43 章 · 正义与倒吊人', durationSec: 390, status: 'generating', genPercent: 72, wordCount: 3540,
        cues: [
          { startSec: 0, endSec: 105, characterId: 'narrator', text: '聚会散去之后，写着交换条件的纸条仍留在青铜桌上。' },
          { startSec: 105, endSec: 200, characterId: 'audrey', text: '“那封信我可以带来，但下一次，我们得换个交接的地方。”' },
          { startSec: 200, endSec: 294, characterId: 'alger', text: '“找一个离码头远点的地方。那里每一扇亮着灯的窗户，都有人盯着。”' },
          { startSec: 294, endSec: 390, characterId: 'narrator', text: '她把纸条折好，等窗外的马车声消失，才伸手拉开窗帘。' },
        ],
      },
      { index: 44, title: '第 44 章 · 愚者的低语', durationSec: 365, status: 'queued', wordCount: 3300 },
      { index: 45, title: '第 45 章 · 廷根市的夜雾', durationSec: 410, status: 'failed', wordCount: 3690 },
    ],
    cast: [
      {
        id: 'narrator',
        name: '旁白',
        roleType: 'narrator',
        roleLabel: '全书叙述',
        voiceId: 'v-nar-warm',
        voiceName: '温润知性女声',
        voiceDesc: '自然克制、带轻度悬疑叙事质感，语速沉稳',
        locked: true,
        toneHz: 235,
        cadence: [235, 250, 222, 240],
        alternatives: [
          { id: 'v-nar-warm', name: '温润知性女声', styleSummary: '自然克制、叙事沉稳，久听不累', toneHz: 235, cadence: [235, 250, 222, 240] },
          { id: 'v-nar-calm-m', name: '低沉剧场男声', styleSummary: '厚实磁感、偏英伦悬疑旁白氛围', toneHz: 148, cadence: [148, 160, 142, 152] },
          { id: 'v-nar-clear', name: '清朗平实中性音', styleSummary: '轻快透明、减少戏剧化渲染', toneHz: 268, cadence: [268, 280, 260, 272] },
        ],
      },
      {
        id: 'klein',
        name: '克莱恩·莫雷蒂',
        aliases: '周明瑞 / 愚者',
        roleType: 'original',
        roleLabel: '主角',
        voiceId: 'v-klein-calm',
        voiceName: '冷静青年男声',
        voiceDesc: '低沉克制但不老成，内心独白略带微嘲与温和',
        locked: true,
        toneHz: 168,
        cadence: [168, 184, 162, 174],
        alternatives: [
          { id: 'v-klein-calm', name: '冷静青年男声', styleSummary: '低沉克制、书卷感与理性兼备', toneHz: 168, cadence: [168, 184, 162, 174] },
          { id: 'v-klein-youth', name: '清冽少年青年音', styleSummary: '更贴近二十出头的轻盈敏锐感', toneHz: 196, cadence: [196, 212, 188, 200] },
          { id: 'v-klein-deep', name: '沉郁神秘低音', styleSummary: '灰雾之上「愚者」威严感更强', toneHz: 138, cadence: [138, 146, 132, 140] },
        ],
      },
      {
        id: 'audrey',
        name: '奥黛丽·霍尔',
        aliases: '正义小姐',
        roleType: 'original',
        roleLabel: '主要角色',
        voiceId: 'v-audrey-bright',
        voiceName: '明亮灵动少女音',
        voiceDesc: '清亮优雅、富有亲和力与好奇情绪起伏',
        locked: false,
        toneHz: 318,
        cadence: [318, 352, 336, 360],
        alternatives: [
          { id: 'v-audrey-bright', name: '明亮灵动少女音', styleSummary: '清透贵族气质、自然带笑意', toneHz: 318, cadence: [318, 352, 336, 360] },
          { id: 'v-audrey-soft', name: '轻柔淑女声线', styleSummary: '更偏克制温柔、语调起伏收敛', toneHz: 288, cadence: [288, 304, 294, 300] },
          { id: 'v-audrey-lively', name: '元气清脆女声', styleSummary: '突出雀跃和探寻神秘的兴奋感', toneHz: 344, cadence: [344, 376, 352, 384] },
        ],
      },
      {
        id: 'alger',
        name: '阿尔杰·威尔逊',
        aliases: '倒吊人',
        roleType: 'original',
        roleLabel: '主要角色',
        voiceId: 'v-alger-grit',
        voiceName: '沉稳沙哑男声',
        voiceDesc: '略带海风沧桑与审慎警觉，咬字有力',
        locked: false,
        toneHz: 132,
        cadence: [132, 142, 126, 136],
        alternatives: [
          { id: 'v-alger-grit', name: '沉稳沙哑男声', styleSummary: '老练谨慎、质感粗粝有层次', toneHz: 132, cadence: [132, 142, 126, 136] },
          { id: 'v-alger-steady', name: '厚重中年男声', styleSummary: '更稳重低沉、减少沙哑颗粒感', toneHz: 120, cadence: [120, 128, 116, 124] },
        ],
      },
    ],
  },
  {
    id: 'teyvat',
    title: '提瓦特的黄昏手记',
    author: '清风拾穗',
    sourceLabel: '同人书源',
    sourceType: 'source',
    coverTheme: {
      bgFrom: '#233B5E',
      bgTo: '#6B4334',
      accent: '#E2BE8E',
      auraPrimary: '#3E5E8C',
      auraSecondary: '#9E6A4F',
      motif: 'teyvat',
    },
    currentChapterIndex: 14,
    currentChapterTitle: '第 14 章 · 璃月港的茶馆旧约',
    totalChapters: 68,
    readPercent: 21,
    audioReadyChapters: 14,
    hasMultiVoice: true,
    lastActiveText: '昨天读至第 14 章',
    chapters: [
      { index: 13, title: '第 13 章 · 荻花洲晚风', durationSec: 310, status: 'ready', wordCount: 2860 },
      {
        index: 14, title: '第 14 章 · 璃月港的茶馆旧约', durationSec: 356, status: 'ready', wordCount: 3210,
        cues: [
          { startSec: 0, endSec: 58, characterId: 't-narrator', text: '暮色漫过玉京台的石阶，三碗不过港的茶香顺着微风飘进街巷。' },
          { startSec: 58, endSec: 118, characterId: 't-zhongli', text: '“旧日契约虽已尘封，但烟火人间的茶盏，仍值得静心细品。”' },
          { startSec: 118, endSec: 178, characterId: 't-lin', text: '“客卿先生，这幅手卷里的山河，好像真的在黄昏里动起来了。”' },
          { startSec: 178, endSec: 238, characterId: 't-narrator', text: '竹帘外海鸥掠过绯云坡的飞檐，远处船坞的灯火次第点亮。' },
          { startSec: 238, endSec: 300, characterId: 't-zhongli', text: '“画师落笔时若心怀山海，后人展卷，自然能听见当年的潮声。”' },
          { startSec: 300, endSec: 356, characterId: 't-lin', text: '“那今晚回绯云坡后，我想把这段听茶的旧约也补在卷尾。”' },
        ],
      },
      { index: 15, title: '第 15 章 · 群玉阁灯火', durationSec: 340, status: 'queued', wordCount: 3090 },
    ],
    cast: [
      {
        id: 't-narrator',
        name: '旁白',
        roleType: 'narrator',
        roleLabel: '全书叙述',
        voiceId: 'v-t-nar',
        voiceName: '温雅叙事女声',
        voiceDesc: '柔和清澈，富有旅行手记的松弛感',
        locked: true,
        toneHz: 248,
        cadence: [248, 260, 240, 252],
        alternatives: [
          { id: 'v-t-nar', name: '温雅叙事女声', styleSummary: '柔和舒缓、适合日常与抒情', toneHz: 248, cadence: [248, 260, 240, 252] },
          { id: 'v-t-nar2', name: '温润书卷男声', styleSummary: '娓娓道来、偏游记风', toneHz: 162, cadence: [162, 174, 156, 166] },
        ],
      },
      {
        id: 't-zhongli',
        name: '钟离',
        aliases: '往生堂客卿 / 摩拉克斯',
        roleType: 'ip',
        roleLabel: '原作角色',
        voiceId: 'v-t-zl',
        voiceName: '醇厚沉稳男中音',
        voiceDesc: '从容典雅、字句舒缓厚重（风格匹配，非原声克隆）',
        locked: true,
        toneHz: 136,
        cadence: [136, 144, 130, 138],
        alternatives: [
          { id: 'v-t-zl', name: '醇厚沉稳男中音', styleSummary: '从容博学、厚实雅正', toneHz: 136, cadence: [136, 144, 130, 138] },
          { id: 'v-t-zl2', name: '清雅儒生青年音', styleSummary: '更轻盈克制、减少低频厚度', toneHz: 160, cadence: [160, 170, 152, 162] },
        ],
      },
      {
        id: 't-lin',
        name: '林砚',
        aliases: '书画学徒',
        roleType: 'original',
        roleLabel: '原创主角',
        voiceId: 'v-t-lin',
        voiceName: '清朗少年男声',
        voiceDesc: '温和真诚、略带好奇与轻快尾音',
        locked: false,
        toneHz: 204,
        cadence: [204, 224, 198, 212],
        alternatives: [
          { id: 'v-t-lin', name: '清朗少年男声', styleSummary: '干净通透、富有青年感', toneHz: 204, cadence: [204, 224, 198, 212] },
          { id: 'v-t-lin2', name: '沉静青年男声', styleSummary: '更内敛稳重、语气平稳', toneHz: 174, cadence: [174, 186, 168, 178] },
        ],
      },
    ],
  },
  {
    id: 'deep-space',
    title: '深空余烬',
    author: '北辰渡',
    sourceLabel: '星海书源',
    sourceType: 'source',
    coverTheme: {
      bgFrom: '#1C3640',
      bgTo: '#3D2B52',
      accent: '#9CC7E8',
      auraPrimary: '#345E69',
      auraSecondary: '#7A5B94',
      motif: 'space',
    },
    currentChapterIndex: 8,
    currentChapterTitle: '第 8 章 · 静默轨道的回响',
    totalChapters: 120,
    readPercent: 7,
    audioReadyChapters: 0,
    hasMultiVoice: false,
    lastActiveText: '3 天前加入书架',
    chapters: [
      { index: 8, title: '第 8 章 · 静默轨道的回响', durationSec: 320, status: 'queued', wordCount: 2950 },
    ],
    cast: [],
  },
  {
    id: 'jiangnan',
    title: '江南烟雨录',
    author: '沈秋白',
    sourceLabel: '本地 EPUB',
    sourceType: 'local-epub',
    coverTheme: {
      bgFrom: '#23443C',
      bgTo: '#5E533B',
      accent: '#DFCFAF',
      auraPrimary: '#3B6E63',
      auraSecondary: '#9D8B68',
      motif: 'jiangnan',
    },
    currentChapterIndex: 3,
    currentChapterTitle: '第 3 章 · 乌篷船与旧伞',
    totalChapters: 46,
    readPercent: 6,
    audioReadyChapters: 5,
    hasMultiVoice: true,
    lastActiveText: '本地导入 · 已生成 5 章',
    chapters: [
      {
        index: 3, title: '第 3 章 · 乌篷船与旧伞', durationSec: 294, status: 'ready', wordCount: 2640,
        cues: [
          { startSec: 0, endSec: 52, characterId: 'j-nar', text: '细雨打在青石桥檐，乌篷船缓缓摇过白墙黛瓦的水巷。' },
          { startSec: 52, endSec: 112, characterId: 'j-shen', text: '“这把油纸伞留在阁楼三年了，今日梅雨又至，倒像是故人依约而来。”' },
          { startSec: 112, endSec: 168, characterId: 'j-nar', text: '檐角铜铃轻响，河埠头的灯影在涟漪里碎成一片温软的金黄。' },
          { startSec: 168, endSec: 232, characterId: 'j-shen', text: '“先把湿透的书箱搬进内堂吧，炉上的桂花乌龙刚好温着。”' },
          { startSec: 232, endSec: 294, characterId: 'j-nar', text: '木门轻掩，雨声被隔在巷外，只剩旧书页翻动的细微沙响。' },
        ],
      },
    ],
    cast: [
      {
        id: 'j-nar',
        name: '旁白',
        roleType: 'narrator',
        roleLabel: '全书叙述',
        voiceId: 'v-j-nar',
        voiceName: '江南温婉女声',
        voiceDesc: '柔润慢板，自带细雨江南诗意氛围',
        locked: true,
        toneHz: 256,
        cadence: [256, 270, 248, 260],
        alternatives: [
          { id: 'v-j-nar', name: '江南温婉女声', styleSummary: '柔润细腻、舒缓耐听', toneHz: 256, cadence: [256, 270, 248, 260] },
          { id: 'v-j-nar2', name: '清润书卷男声', styleSummary: '清淡素雅、古意悠长', toneHz: 166, cadence: [166, 176, 160, 170] },
        ],
      },
      {
        id: 'j-shen',
        name: '沈知微',
        aliases: '旧书坊主',
        roleType: 'original',
        roleLabel: '主角',
        voiceId: 'v-j-shen',
        voiceName: '清朗温润青年音',
        voiceDesc: '语调从容清澈，尾音轻敛如竹叶落水',
        locked: false,
        toneHz: 178,
        cadence: [178, 190, 172, 184],
        alternatives: [
          { id: 'v-j-shen', name: '清朗温润青年音', styleSummary: '温雅书生气、吐字清透', toneHz: 178, cadence: [178, 190, 172, 184] },
          { id: 'v-j-shen2', name: '低缓沉静男声', styleSummary: '内敛克制、更具旧事沧桑感', toneHz: 152, cadence: [152, 162, 146, 156] },
        ],
      },
    ],
  },
  {
    id: 'changan',
    title: '长安十二时辰',
    author: '马伯庸',
    sourceLabel: '经典书源',
    sourceType: 'source',
    coverTheme: {
      bgFrom: '#4A2520',
      bgTo: '#241B19',
      accent: '#E2B887',
      auraPrimary: '#7C3E32',
      auraSecondary: '#B38754',
      motif: 'changan',
    },
    currentChapterIndex: 19,
    currentChapterTitle: '第 19 章 · 望楼传信',
    totalChapters: 28,
    readPercent: 68,
    audioReadyChapters: 28,
    hasMultiVoice: true,
    lastActiveText: '全本 28 章已配音',
    chapters: [
      {
        index: 19, title: '第 19 章 · 望楼传信', durationSec: 376, status: 'ready', wordCount: 3420,
        cues: [
          { startSec: 0, endSec: 64, characterId: 'c-nar', text: '上元灯影初上，西市望楼的鼓声在暮色里骤然急促起来。' },
          { startSec: 64, endSec: 136, characterId: 'c-zhang', text: '“看清楚望楼的旗语——酉时三刻之前，长安城里这一百零八坊，一步也不能乱。”' },
          { startSec: 136, endSec: 198, characterId: 'c-nar', text: '长街尽头铁甲摩擦声隐隐逼近，万家花灯在晚风中猎猎摇晃。' },
          { startSec: 198, endSec: 268, characterId: 'c-zhang', text: '“把十字街口的胡商车队疏开，给靖安司的快马留出一条活路！”' },
          { startSec: 268, endSec: 326, characterId: 'c-nar', text: '望楼木牌翻飞如急雨，暗红火光映出飞檐下紧绷的刀锋。' },
          { startSec: 326, endSec: 376, characterId: 'c-zhang', text: '“再给我半柱香——只要守住坊门，今夜的长安灯火就不会灭。”' },
        ],
      },
    ],
    cast: [
      {
        id: 'c-nar',
        name: '旁白',
        roleType: 'narrator',
        roleLabel: '全书叙述',
        voiceId: 'v-c-nar',
        voiceName: '苍劲古风男声',
        voiceDesc: '节奏紧迫沉稳，鼓点感叙事',
        locked: true,
        toneHz: 146,
        cadence: [146, 158, 140, 150],
        alternatives: [
          { id: 'v-c-nar', name: '苍劲古风男声', styleSummary: '厚重紧迫、历史悬疑感强', toneHz: 146, cadence: [146, 158, 140, 150] },
          { id: 'v-c-nar2', name: '冷峻纪实男中音', styleSummary: '干脆利落、如军报疾书', toneHz: 158, cadence: [158, 168, 152, 162] },
        ],
      },
      {
        id: 'c-zhang',
        name: '张小敬',
        aliases: '五尊阎罗',
        roleType: 'original',
        roleLabel: '主角',
        voiceId: 'v-c-zhang',
        voiceName: '冷冽粗粝男低音',
        voiceDesc: '沙哑干脆、短促有力，暗藏十年不良人锋芒',
        locked: true,
        toneHz: 128,
        cadence: [128, 138, 122, 132],
        alternatives: [
          { id: 'v-c-zhang', name: '冷冽粗粝男低音', styleSummary: '沙哑沉稳、市井孤勇感十足', toneHz: 128, cadence: [128, 138, 122, 132] },
          { id: 'v-c-zhang2', name: '沉毅硬朗男中音', styleSummary: '咬字凌厉、压迫感更强', toneHz: 140, cadence: [140, 150, 134, 144] },
        ],
      },
    ],
  },
  {
    id: 'dune',
    title: '沙丘：厄拉科斯',
    author: '弗兰克·赫伯特',
    sourceLabel: '本地 TXT',
    sourceType: 'local-txt',
    coverTheme: {
      bgFrom: '#5C4328',
      bgTo: '#242936',
      accent: '#EBD0A7',
      auraPrimary: '#8C683E',
      auraSecondary: '#3A506B',
      motif: 'dune',
    },
    currentChapterIndex: 5,
    currentChapterTitle: '第 5 章 · 戈姆刺试炼',
    totalChapters: 48,
    readPercent: 11,
    audioReadyChapters: 0,
    hasMultiVoice: false,
    lastActiveText: '本地 TXT · 待配音',
    chapters: [
      { index: 5, title: '第 5 章 · 戈姆刺试炼', durationSec: 410, status: 'queued', wordCount: 3680 },
    ],
    cast: [],
  },
];

/* Subtle Web Audio preview tone generator (no backend, realistic gentle acoustic audition feedback) */
let audioCtx: AudioContext | null = null;
let activeOscillators: OscillatorNode[] = [];

export function stopVoiceAuditionPreview(): void {
  activeOscillators.forEach((osc) => {
    try {
      osc.stop();
      osc.disconnect();
    } catch {
      // Already stopped
    }
  });
  activeOscillators = [];
}

export function playVoiceAuditionPreview(toneHz: number, cadence: number[]): void {
  try {
    stopVoiceAuditionPreview();
    const AudioContextClass = window.AudioContext || (window as unknown as { webkitAudioContext: typeof AudioContext }).webkitAudioContext;
    if (!AudioContextClass) return;
    if (!audioCtx) audioCtx = new AudioContextClass();
    if (audioCtx.state === 'suspended') {
      void audioCtx.resume();
    }
    const now = audioCtx.currentTime;
    const notes = cadence.length ? cadence : [toneHz, toneHz * 1.08, toneHz * 0.96, toneHz * 1.03];
    const stepSec = 0.24;
    const batch: OscillatorNode[] = [];
    notes.forEach((freq, idx) => {
      if (!audioCtx) return;
      const osc = audioCtx.createOscillator();
      const gain = audioCtx.createGain();
      const start = now + idx * stepSec;
      osc.type = 'sine';
      osc.frequency.setValueAtTime(freq, start);
      gain.gain.setValueAtTime(0.0001, start);
      gain.gain.exponentialRampToValueAtTime(0.045, start + 0.04);
      gain.gain.exponentialRampToValueAtTime(0.0001, start + stepSec - 0.02);
      osc.connect(gain);
      gain.connect(audioCtx.destination);
      osc.start(start);
      osc.stop(start + stepSec);
      batch.push(osc);
    });
    activeOscillators = batch;
  } catch {
    // Graceful no-op if audio blocked
  }
}

export function formatTime(sec: number): string {
  const safe = Math.max(0, Math.floor(sec));
  const m = Math.floor(safe / 60);
  const s = safe % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}
