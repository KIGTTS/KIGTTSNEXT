"""Official source links shown by both the KPM web and Android Markdown detail pages."""

COPY = {
    "zh-CN": ("来源", "打开项目主页", "许可证", "查看许可原文", "从官网获取后手动导入"),
    "zh-TW": ("來源", "開啟專案首頁", "授權", "查看授權原文", "從官網取得後手動匯入"),
    "en": ("Source", "Open project website", "License", "Read the license", "Get from the publisher and import manually"),
    "ja": ("配布元", "プロジェクトサイトを開く", "ライセンス", "ライセンスの原文を読む", "配布元から入手して手動で読み込む"),
    "ko": ("출처", "프로젝트 홈페이지 열기", "라이선스", "라이선스 원문 보기", "공식 사이트에서 받은 뒤 직접 가져오기"),
}


def source_readme(source, locale="zh-CN"):
    links = source.get("externalFonts", [])
    if not links:
        return ""
    lines = ["## " + COPY[locale][-1]]
    lines += [f"- [{item['name']}]({item['url']})" for item in links]
    return "\n".join(lines)


def font_description(font, locked, locale):
    source, project, license_label, license_link, _ = COPY[locale]
    return "\n\n".join(filter(None, (
        locked.get("descriptions", {}).get(locale),
        f"{source} · [{locked.get('publisher', project)}]({locked['homepage']})",
        f"{license_label} · {font['license']} · [{license_link}]({font['licenseUrl']})",
    )))
