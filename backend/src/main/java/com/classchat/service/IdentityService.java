package com.classchat.service;

import com.classchat.dto.ChatDtos.IdentityVO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class IdentityService {

    private static final List<String> ADJECTIVES = List.of(
            "晚风里的", "图书馆的", "操场漫步的", "自习室的", "晴空下的",
            "梧桐树下的", "食堂干饭的", "早八清醒的", "微风拂面的", "星光下的",
            "教学楼顶的", "银杏叶旁的", "安静发呆的", "满分路过的", "咖啡续命的"
    );

    private static final List<String> ANIMALS = List.of(
            "橘猫", "柴犬", "小狐狸", "企鹅", "水獭",
            "小浣熊", "白鸽", "松鼠", "考拉", "蓝鲸",
            "小刺猬", "海豚", "折耳猫", "垂耳兔", "小熊猫"
    );

    private static final List<String> AVATAR_PRESETS = List.of(
            "🐱|#DBEAFE|#2563EB",
            "🐶|#FEF3C7|#D97706",
            "🦊|#FFEDD5|#EA580C",
            "🐧|#E0F2FE|#0284C7",
            "🦦|#CCFBF1|#0D9488",
            "🦝|#F3E8FF|#9333EA",
            "🕊️|#F1F5F9|#475569",
            "🐿️|#FEF9C3|#CA8A04",
            "🐨|#E2E8F0|#334155",
            "🐳|#CFFAFE|#0891B2",
            "🦔|#FCE7F3|#DB2777",
            "🐬|#DBEAFE|#1D4ED8",
            "🐰|#FFE4E6|#E11D48",
            "🐼|#DCFCE7|#16A34A",
            "🦉|#EDE9FE|#7C3AED"
    );

    public IdentityVO createIdentity(String existingToken) {
        ThreadLocalRandom rnd = ThreadLocalRandom.current();
        String token = (existingToken != null && !existingToken.isBlank())
                ? existingToken.trim()
                : UUID.randomUUID().toString().replace("-", "");
        String adj = ADJECTIVES.get(rnd.nextInt(ADJECTIVES.size()));
        String animal = ANIMALS.get(rnd.nextInt(ANIMALS.size()));
        int num = rnd.nextInt(10, 100);
        String nickname = adj + animal + "#" + num;
        String avatar = AVATAR_PRESETS.get(rnd.nextInt(AVATAR_PRESETS.size()));
        return new IdentityVO(token, nickname, avatar);
    }
}
