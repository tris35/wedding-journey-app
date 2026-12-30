package com.thelegend.staff;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 从 TimeTree 通知的字认出：单号、事项、日期、时间。认不到就留空，不猜 */
final class Parse {
    String no = "", step = "", date = "", time = "";
    boolean inside; // 内部的事，不关顾客

    private static final int CI = Pattern.CASE_INSENSITIVE;
    // 单号：四个数字，前面可以有 WM / TL；不能是年份、日期、时间
    private static final Pattern NO = Pattern.compile("(?<![\\d:/.\\-A-Za-z])((?:WM|TL)\\s?)?(\\d{4})(?![\\d:/.年]|-\\d)", CI);
    private static final Pattern INSIDE = Pattern.compile("pack|精修|修改|\\bqc\\b|邮寄|makeup|化妆|不能拍|\\bhold\\b|unpaid|half\\s?day|\\boff\\b|interview|meeting", CI);
    private static final String MON = "(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\.?";
    private static final Pattern DATE = Pattern.compile("(?:\\d{4}年)?\\d{1,2}月\\d{1,2}[日号號]|\\d{4}[/.-]\\d{1,2}[/.-]\\d{1,2}|(?<![\\d/])\\d{1,2}/\\d{1,2}(?:/\\d{2,4})?(?![\\d/])|\\b" + MON + "\\s\\d{1,2}(?!\\d|:)(?:,?\\s\\d{4})?|\\b\\d{1,2}\\s" + MON + "(?:\\s\\d{4})?", CI);
    private static final Pattern TIME = Pattern.compile("(?:早上|上午|中午|下午|晚上|傍晚)\\s?\\d{1,2}(?:[:：]\\d{2}|[点點](?:半|\\d{1,2}分)?)?|\\b\\d{1,2}(?:[:.]\\d{2})?\\s?[ap]\\.?m\\b\\.?|(?<!\\d)\\d{1,2}[:：]\\d{2}(?!\\d)", CI);

    static Parse of(String raw) {
        Parse p = new Parse();
        String s = raw == null ? "" : raw.replace('\u00a0', ' ').replace('\u202f', ' ');
        p.date = find(DATE, s);
        p.time = find(TIME, s);
        String rest = DATE.matcher(s).replaceAll(" ");
        Matcher m = NO.matcher(rest);
        while (m.find()) {
            String pre = m.group(1) == null ? "" : m.group(1).trim().toUpperCase();
            int n = Integer.parseInt(m.group(2));
            if (pre.isEmpty() && n >= 2024 && n <= 2035) continue; // 年份
            p.no = (pre.isEmpty() ? "TL" : pre) + m.group(2);
            break;
        }
        p.inside = INSIDE.matcher(s).find();
        p.step = step(s, !p.no.isEmpty());
        return p;
    }

    private static String find(Pattern p, String s) { Matcher m = p.matcher(s); return m.find() ? m.group().trim() : ""; }
    private static boolean has(String s, String re) { return Pattern.compile(re, CI).matcher(s).find(); }

    private static String step(String s, boolean no) {
        if (has(s, "取\\s?(?:AD|[礼禮]服|dinner)")) return "取礼服";
        if (has(s, "取.{0,3}相[册冊]|领.{0,3}相[册冊]")) return "领取相册";
        boolean style = has(s, "[谈談][风風]格|concept"), dress = has(s, "[选選试試换換].{0,8}(?:[礼禮]服|衣服|coat)|[选選试試]\\s?AD"), ad = has(s, "(?<![A-Za-z])AD(?![A-Za-z])");
        if (style && dress) return "谈风格 + " + (ad ? "选AD礼服" : "选礼服");
        if (style) return "谈风格";
        if (has(s, "[选選]\\s?(?:照)?片")) return "选片";
        if (dress) return ad ? "选AD礼服" : "选礼服";
        if (has(s, "补拍|補拍")) return "补拍";
        if (has(s, "拍[摄攝]|(?<![A-Za-z])PW(?![A-Za-z])")) return "拍摄";
        return "";
    }
    boolean ready() { return !inside && !no.isEmpty() && !step.isEmpty() && !date.isEmpty(); }
}
