"""Official source links shown by both the KPM web and Android Markdown detail pages."""

COPY = {
    "zh-CN": ("来源", "打开项目主页", "许可证", "查看许可原文"),
    "zh-TW": ("來源", "開啟專案首頁", "授權", "查看授權原文"),
    "en": ("Source", "Open project website", "License", "Read the license"),
    "ja": ("配布元", "プロジェクトサイトを開く", "ライセンス", "ライセンスの原文を読む"),
    "ko": ("출처", "프로젝트 홈페이지 열기", "라이선스", "라이선스 원문 보기"),
}


def font_description(font, locked, locale):
    source, project, license_label, license_link = COPY[locale]
    return "\n\n".join(filter(None, (
        locked.get("descriptions", {}).get(locale),
        f"{source} · [{locked.get('publisher', project)}]({locked['homepage']})",
        f"{license_label} · {font['license']} · [{license_link}]({font['licenseUrl']})",
    )))
