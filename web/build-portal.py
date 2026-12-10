# -*- coding: utf-8 -*-
"""生成 Natity 官网静态多页站点（利于搜索引擎抓取）
输出：E:\\ChatApp\\web\\portal\\*.html + robots.txt + sitemap.xml
"""
import io, os

OUT = r"E:\ChatApp\web\portal"
os.makedirs(OUT, exist_ok=True)

SITE = "https://natity.org"
KUAISHOU = "https://www.kuaishou.com/profile/3xpbfehc3ntttbi"
BILI = "https://space.bilibili.com/3546746093308493"
GH = "https://github.com/Natity/TiuTiu"
GITEE = "https://gitee.com/Mialow"
QQGROUP = "https://qm.qq.com/cgi-bin/qm/qr?k=1101964816"
MAIL = "mailto:3944192464@qq.com"

CSS = """
  :root{
    --blue:#1a7cf5; --blue-d:#0f66d0; --ink:#1b1f24; --ink2:#3d4650;
    --gray:#7a838f; --line:#e6e9ee; --bg:#f4f6f9; --card:#fff;
  }
  *{margin:0;padding:0;box-sizing:border-box}
  body{background:var(--bg);color:var(--ink);font:14px/1.7 -apple-system,"Segoe UI","Microsoft YaHei",sans-serif}
  a{color:inherit;text-decoration:none}
  a:hover{color:var(--blue)}
  .wrap{max-width:1240px;margin:0 auto;padding:0 16px}
  .topbar{background:#fff;border-bottom:1px solid var(--line);position:sticky;top:0;z-index:20}
  .topbar .row{display:flex;align-items:center;gap:14px;height:64px}
  .brand{display:flex;align-items:center;gap:9px;font-size:21px;font-weight:700}
  .brand i{width:34px;height:34px;border-radius:9px;background:#111;color:#fff;font-style:normal;
    display:flex;align-items:center;justify-content:center;font-size:19px;font-weight:800}
  .chip{display:inline-flex;align-items:center;gap:6px;padding:5px 12px;border-radius:999px;
    background:#eef4ff;color:var(--blue);font-size:12.5px;font-weight:600}
  .search{flex:1;max-width:400px;margin-left:8px;position:relative}
  .search input{width:100%;height:38px;border-radius:19px;border:1px solid var(--line);
    background:#f7f9fc;padding:0 16px;font-size:13.5px;outline:none}
  .acts{margin-left:auto;display:flex;gap:10px;align-items:center}
  .btn{display:inline-flex;align-items:center;justify-content:center;gap:6px;height:36px;
    padding:0 18px;border-radius:18px;font-size:13.5px;font-weight:600;cursor:pointer;border:0}
  .btn.primary{background:var(--blue);color:#fff}
  .btn.primary:hover{background:var(--blue-d);color:#fff}
  .btn.line{border:1px solid var(--line);background:#fff;color:var(--ink2)}
  .channel{background:#fff;border-bottom:1px solid var(--line);position:sticky;top:64px;z-index:19}
  .channel .row{display:flex;gap:26px;height:46px;align-items:center;overflow-x:auto}
  .channel a{font-size:14.5px;color:var(--ink2);white-space:nowrap;position:relative;padding:12px 0}
  .channel a.on{color:var(--blue);font-weight:700}
  .channel a.on::after{content:"";position:absolute;left:0;right:0;bottom:0;height:3px;border-radius:2px;background:var(--blue)}
  main{padding:22px 0 44px;min-height:calc(100vh - 250px)}
  .grid{display:grid;grid-template-columns:minmax(0,1fr) 330px;gap:22px;align-items:start}
  .panel{background:var(--card);border-radius:12px;padding:22px;border:1px solid var(--line)}
  .panel + .panel{margin-top:20px}
  .panel h1{font-size:29px;line-height:1.45;font-weight:800;letter-spacing:-.3px;margin-bottom:12px}
  .panel h1 span{color:var(--blue)}
  .panel h2{font-size:16px;font-weight:700;margin-bottom:14px;display:flex;align-items:center;gap:8px}
  .panel h2 em{font-style:normal;width:4px;height:16px;border-radius:2px;background:var(--blue)}
  .panel p.lead{color:var(--gray);font-size:13.5px;line-height:1.95}
  .panel p.lead + p.lead{margin-top:10px}
  .quick{display:grid;grid-template-columns:repeat(auto-fit,minmax(180px,1fr));gap:12px;margin-top:22px}
  .quick a{display:flex;align-items:center;gap:12px;padding:14px;border-radius:11px;
    background:#f7f9fc;border:1px solid var(--line);transition:.15s}
  .quick a:hover{background:#eef4ff;border-color:#cfe0fb;transform:translateY(-2px)}
  .quick i{width:38px;height:38px;border-radius:10px;background:#e8eef8;color:#2b5f9e;
    display:flex;align-items:center;justify-content:center;font-size:17px;font-style:normal;font-weight:800;flex:0 0 38px}
  .quick b{display:block;font-size:14px}
  .quick span{display:block;color:var(--gray);font-size:12px}
  .prod{display:flex;gap:16px;padding:16px 0;border-bottom:1px solid var(--line);align-items:flex-start}
  .prod:last-child{border-bottom:0}
  .prod .ico{width:46px;height:46px;border-radius:12px;flex:0 0 46px;
    background:linear-gradient(135deg,#e8f0fd,#d6e6fb);color:#2b5f9e;
    display:flex;align-items:center;justify-content:center;font-size:19px;font-weight:800}
  .prod .body{flex:1;min-width:0}
  .prod .body b{font-size:15px;display:flex;align-items:center;gap:8px;flex-wrap:wrap}
  .prod .body p{color:var(--gray);font-size:13px;margin-top:3px}
  .tag{font-size:11px;border-radius:999px;padding:1px 8px;font-weight:600}
  .tag.ok{color:#2b7d4f;background:#e7f6ee}
  .tag.dev{color:#8a6d3b;background:#fdf3e2}
  .tag.priv{color:#7a5aa8;background:#f2ecfd}
  .prod .go{align-self:center;font-size:13px;color:var(--blue);font-weight:600;white-space:nowrap}
  .social{display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:14px}
  .social a{display:flex;align-items:center;gap:14px;padding:18px;border-radius:12px;
    border:1px solid var(--line);background:#fff;transition:.15s}
  .social a:hover{border-color:#cfe0fb;background:#f7fbff;transform:translateY(-2px)}
  .social i{width:44px;height:44px;border-radius:12px;display:flex;align-items:center;justify-content:center;
    font-size:18px;font-style:normal;font-weight:800;flex:0 0 44px;color:#fff}
  .social .b{display:block;font-size:14.5px;font-weight:700}
  .social .s{display:block;color:var(--gray);font-size:12.5px;word-break:break-all}
  .timeline .tl{display:flex;gap:16px;padding:14px 0;border-bottom:1px dashed var(--line)}
  .timeline .tl:last-child{border-bottom:0}
  .timeline .when{flex:0 0 92px;color:#a7b0bc;font-size:12.5px;padding-top:2px}
  .timeline .what b{font-size:14.5px;display:block;margin-bottom:3px}
  .timeline .what span{color:var(--gray);font-size:13px}
  .meta-list{display:flex;flex-direction:column;gap:10px;font-size:13px;color:var(--gray)}
  .meta-list div{display:flex;justify-content:space-between;gap:10px}
  .meta-list b{color:var(--ink2);font-weight:600}
  .official{
    display:inline-flex;align-items:center;gap:4px;vertical-align:middle;
    font-size:11px;font-weight:700;color:#1a7cf5;background:#eaf3ff;
    border:1px solid #cfe2ff;border-radius:999px;padding:1px 8px;margin-left:8px;
  }
  .official::before{content:"✓";font-size:10px}
  .brand .official{margin-left:6px;font-size:10.5px;padding:1px 7px}
  footer{background:#fff;border-top:1px solid var(--line);padding:26px 0;color:var(--gray);font-size:13px}
  footer .frow{display:flex;gap:28px;flex-wrap:wrap;justify-content:space-between}
  @media (max-width:980px){.grid{grid-template-columns:1fr}.panel h1{font-size:23px}.search{display:none}}
"""


def page(slug, title, desc, active, body_html, extra_head=""):
    canon = SITE + ("/" if slug == "" else "/" + slug)
    nav = [
        ("", "首页"), ("products", "产品"), ("news", "动态"),
        ("about", "关于"), ("contact", "联系"),
    ]
    links = "\n      ".join(
        '<a href="/{0}"{1}>{2}</a>'.format(
            (s + ("" if s == "" else ".html")).replace(".html", "") if s else "",
            ' class="on"' if s == active else "", t)
        for s, t in nav
    )
    # 生成干净的链接：/ 与 /products 等
    links = []
    for s, t in nav:
        href = "/" if s == "" else "/" + s
        cls = ' class="on"' if s == active else ""
        links.append('<a href="{0}"{1}>{2}</a>'.format(href, cls, t))
    links = "\n      ".join(links)

    html = """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{title}</title>
<meta name="description" content="{desc}">
<meta name="keywords" content="Natity,TiuTiu,即时通讯,自建聊天,开源聊天软件,Mialow">
<link rel="canonical" href="{canon}">
<meta name="robots" content="index,follow,max-image-preview:large">
<meta property="og:type" content="website">
<meta property="og:site_name" content="Natity">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{desc}">
<meta property="og:url" content="{canon}">
<meta property="og:image" content="https://tt.natity.org/assets/icon-512.png">
<meta name="twitter:card" content="summary_large_image">
<link rel="icon" type="image/png" sizes="32x32" href="https://tt.natity.org/assets/favicon-32.png">
<link rel="apple-touch-icon" href="https://tt.natity.org/assets/apple-touch-icon.png">
<script type="application/ld+json">
{{
  "@context": "https://schema.org",
  "@type": "Organization",
  "name": "Natity",
  "alternateName": "Natity 官方网站",
  "url": "{site}",
  "founder": {{ "@type": "Person", "name": "Mialow", "url": "https://github.com/Natity" }},
  "logo": "https://tt.natity.org/assets/icon-512.png",
  "description": "Natity 是一家独立软件公司，对外发布的产品为 TiuTiu 即时通讯。",
  "sameAs": [
    "{kuaishou}",
    "{bili}",
    "{gh}",
    "{gitee}"
  ],
  "contactPoint": {{
    "@type": "ContactPoint",
    "contactType": "customer support",
    "email": "3944192464@qq.com"
  }}
}}
</script>
<script type="application/ld+json">
{{
  "@context": "https://schema.org",
  "@type": "WebSite",
  "name": "Natity",
  "alternateName": ["Natity 官网", "Natity 官方网站"],
  "url": "{site}",
  "inLanguage": "zh-CN",
  "publisher": {{ "@type": "Person", "name": "Mialow" }}
}}
</script>
{extra}
<style>{css}</style>
</head>
<body>

<div class="topbar">
  <div class="wrap row">
    <a class="brand" href="/"><i>N</i>Natity<span class="official">官方</span></a>
    <span class="chip">独立软件公司</span>
    <div class="search">
      <input placeholder="搜索产品、动态、联系方式" onkeydown="if(event.key==='Enter')location='/contact'">
    </div>
    <div class="acts">
      <a class="btn line" href="{gh}" target="_blank" rel="noopener">GitHub</a>
      <a class="btn primary" href="/products">查看产品</a>
    </div>
  </div>
</div>

<div class="channel">
  <div class="wrap row">
      {links}
  </div>
</div>

<main class="wrap">
{body}
</main>

<footer>
  <div class="wrap frow">
    <span>© 2026 Natity · 河南 · 3944192464@qq.com</span>
    <span>
      <a href="/products">产品</a> ·
      <a href="https://tt.natity.org/" target="_blank" rel="noopener">TiuTiu</a> ·
      <a href="{gh}" target="_blank" rel="noopener">GitHub</a> ·
      <a href="/contact">联系</a>
    </span>
  </div>
</footer>

</body>
</html>
""".format(title=title, desc=desc, canon=canon, site=SITE, kuaishou=KUAISHOU,
           bili=BILI, gh=GH, gitee=GITEE, extra=extra_head, css=CSS,
           links=links, body=body_html)
    return html


def aside_recent():
    return """
      <aside>
        <section class="panel">
          <h2><em></em>最近更新</h2>
          <div class="meta-list">
            <div><span>TiuTiu 安卓</span><b>5.9.2</b></div>
            <div><span>TiuTiu 电脑</span><b>2.8.0</b></div>
            <div><span>服务端</span><b>Python 单文件</b></div>
            <div><span>门户</span><b>本次改版</b></div>
          </div>
        </section>
        <section class="panel">
          <h2><em></em>关注我们</h2>
          <div class="meta-list">
            <div><span>QQ 群</span><b>1101964816</b></div>
            <div><span>快手</span><b>Natity</b></div>
            <div><span>B 站</span><b>3546746093308493</b></div>
            <div><span>GitHub</span><b>Natity</b></div>
            <div><span>Gitee</span><b>Mialow</b></div>
          </div>
          <p style="margin-top:14px"><a class="btn line" href="/contact" style="width:100%">查看全部入口</a></p>
        </section>
      </aside>"""


# ---------------- 首页 ----------------
home_body = """
    <div class="grid">
      <div>
        <section class="panel">
          <h1>我们做<span>真正能用</span>的软件</h1>
          <p class="lead">
            Natity 是一家独立软件公司，产品线覆盖即时通讯、站点工具与内部系统。
            我们规模不大，但每款产品都自己长期使用：源码、校验值公开，没做好的地方直接写明。
          </p>
          <p class="lead">目前对外发布的产品是 TiuTiu 即时通讯，其余在筹备或仅供内部使用。</p>

          <div class="quick">
            <a href="/products"><i>▦</i><span><b>产品矩阵</b><span>已上线 / 筹备中 / 内部</span></span></a>
            <a href="https://tt.natity.org/" target="_blank" rel="noopener"><i>T</i><span><b>TiuTiu 下载</b><span>安卓 820 KB · 电脑 68 KB</span></span></a>
            <a href="/news"><i>↻</i><span><b>更新动态</b><span>版本与改动记录</span></span></a>
            <a href="/contact"><i>✉</i><span><b>关注我们</b><span>快手 / B站 / GitHub / Gitee / QQ 群</span></span></a>
          </div>
        </section>

        <section class="panel">
          <h2><em></em>我们怎么做事</h2>
          <div class="prod">
            <div class="ico">1</div>
            <div class="body"><b>先做完，再宣传</b>
              <p>没实现的功能不会写进宣传页。端到端加密没做完，页面上就写「暂未实现」。</p></div>
          </div>
          <div class="prod">
            <div class="ico">2</div>
            <div class="body"><b>能公开的都公开</b>
              <p>客户端与服务端源码、每个安装包的 SHA-256、已知缺陷，都放在明面上。</p></div>
          </div>
          <div class="prod">
            <div class="ico">3</div>
            <div class="body"><b>不碰无关的数据</b>
              <p>不接广告与统计 SDK，不申请通讯录、短信、定位权限，不做用户画像。</p></div>
          </div>
        </section>
      </div>
""" + aside_recent() + """
    </div>
"""

# ---------------- 产品 ----------------
products_body = """
    <div class="grid">
      <div>
        <section class="panel">
          <h2><em></em>产品矩阵</h2>
          <p class="lead">TiuTiu 是其中之一。标注「内部」的产品不对外提供下载。</p>

          <div class="prod">
            <div class="ico">T</div>
            <div class="body">
              <b>TiuTiu 即时通讯 <span class="tag ok">已上线</span><span class="official">官方</span></b>
              <p>安卓与 Windows 双端。群聊、文件、表情包、通知栏、一键更新。820 KB / 68 KB。</p>
            </div>
            <a class="go" href="https://tt.natity.org/" target="_blank" rel="noopener">进入 →</a>
          </div>

          <div class="prod">
            <div class="ico">⚙</div>
            <div class="body">
              <b>TiuTiu 服务端 <span class="tag ok">已上线</span><span class="official">官方</span></b>
              <p>单文件 Python + SQLite，systemd 常驻。随源码公开，可以自建一套。</p>
            </div>
            <a class="go" href="{gh}" target="_blank" rel="noopener">看源码 →</a>
          </div>

          <div class="prod">
            <div class="ico">▭</div>
            <div class="body">
              <b>Natity 站点工具 <span class="tag dev">筹备中</span></b>
              <p>内部在用的静态站点发布与哈希校验流程，稳定后再考虑公开。</p>
            </div>
            <span class="go" style="color:#aab3bf">未公开</span>
          </div>

          <div class="prod">
            <div class="ico">🔒</div>
            <div class="body">
              <b>TiuTiu 管理端 <span class="tag priv">内部使用</span></b>
              <p>建号、删除、限时封禁、限时禁言、发布通知。只供我们自己使用，不对外提供下载。</p>
            </div>
            <span class="go" style="color:#aab3bf">不公开</span>
          </div>
        </section>
      </div>
      <aside>
        <section class="panel">
          <h2><em></em>下载</h2>
          <div class="meta-list">
            <div><span>安卓版</span><b><a href="https://tt.natity.org/download/TiuTiu.apk">820 KB</a></b></div>
            <div><span>电脑版</span><b><a href="https://tt.natity.org/download/TiuTiu.exe">68 KB</a></b></div>
            <div><span>校验值</span><b><a href="https://tt.natity.org/download/hashes.json">hashes.json</a></b></div>
          </div>
        </section>
        <section class="panel">
          <h2><em></em>许可</h2>
          <p class="lead">客户端与服务端源码以 MIT 许可公开，可以自由使用、修改、分发；保留版权声明即可。</p>
        </section>
      </aside>
    </div>
""".replace("{gh}", GH)

# ---------------- 动态 ----------------
news_body = """
    <div class="grid">
      <div>
        <section class="panel">
          <h2><em></em>更新动态</h2>
          <div class="timeline">
            <div class="tl"><div class="when">2026-12-10</div>
              <div class="what"><b>官网改版</b>
                <p>门户改为公司级，TiuTiu 放到产品与快捷入口；新增产品矩阵、联系入口。</p></div></div>
            <div class="tl"><div class="when">2026-12-10</div>
              <div class="what"><b>TiuTiu Windows 2.8.0</b>
                <p>修复 TLS 1.2 导致连不上服务器；会话列表与消息气泡重写；邮箱验证码注册；同步间隔 1.5 秒。</p></div></div>
            <div class="tl"><div class="when">2026-12-09</div>
              <div class="what"><b>TiuTiu 5.9.2</b>
                <p>图片改 WebP，安装包 14.3 MB → 820 KB；聊天同步 2 秒 → 1.2 秒；点聊天头像看资料卡。</p></div></div>
            <div class="tl"><div class="when">2026-12-09</div>
              <div class="what"><b>TiuTiu 5.8.0</b>
                <p>账号精简为头像 / 名字 / TiuTiu号 / 密码，登录只认号；邮箱验证码注册与找回密码。</p></div></div>
            <div class="tl"><div class="when">2026-12-08</div>
              <div class="what"><b>4.0 – 4.4 系列</b>
                <p>深色主题与矢量图标、群公告 / 群成员 / 群主转让、官方群自动加入、管理端封禁与禁言。</p></div></div>
          </div>
        </section>
      </div>
      <aside>
        <section class="panel">
          <h2><em></em>订阅方式</h2>
          <p class="lead" style="margin-bottom:12px">没有邮件列表，更新只在这几个地方同步发：</p>
          <div class="meta-list">
            <div><span>GitHub</span><b><a href="https://github.com/Natity/TiuTiu/releases" target="_blank" rel="noopener">Releases</a></b></div>
            <div><span>QQ 群</span><b><a href="{qq}" target="_blank" rel="noopener">1101964816</a></b></div>
            <div><span>下载站</span><b><a href="https://tt.natity.org/" target="_blank" rel="noopener">tt.natity.org</a></b></div>
          </div>
        </section>
      </aside>
    </div>
""".replace("{qq}", QQGROUP)

# ---------------- 关于 ----------------
about_body = """
    <div class="grid">
      <div>
        <section class="panel">
          <h2><em></em>关于 Natity</h2>
          <p class="lead">
            Natity 是一家独立软件公司，由 Mialow 创办。产品线比较宽：有对外发布的即时通讯，
            也有内部在用的工具。不论大小，判断标准都一样：安装包多大、要什么权限、数据存在哪、出了问题谁负责。
          </p>
          <p class="lead">
            目前唯一公开的产品是 TiuTiu 即时通讯。它跑在我们自己的服务器上，源码在 GitHub，
            每个版本都提供 SHA-256 校验值；还没做好的功能（比如端到端加密）会明说没做。
          </p>
        </section>

        <section class="panel">
          <h2><em></em>三条原则</h2>
          <div class="prod">
            <div class="ico">1</div>
            <div class="body"><b>做完再说</b>
              <p>没实现的功能不进宣传页；已知问题写在下载站的说明里，不藏着。</p></div>
          </div>
          <div class="prod">
            <div class="ico">2</div>
            <div class="body"><b>能公开就公开</b>
              <p>源码、校验值、发布记录、服务状态，能放出来的都放在外面。</p></div>
          </div>
          <div class="prod">
            <div class="ico">3</div>
            <div class="body"><b>不碰无关数据</b>
              <p>不接广告与统计 SDK；权限只留必须用的，能不用就不用。</p></div>
          </div>
        </section>
      </div>
      <aside>
        <section class="panel">
          <h2><em></em>创始人</h2>
          <div class="meta-list">
            <div><span>创始人</span><b>Mialow</b></div>
            <div><span>GitHub</span><b><a href="{gh}" target="_blank" rel="noopener">Natity</a></b></div>
            <div><span>Gitee</span><b><a href="{gitee}" target="_blank" rel="noopener">Mialow</a></b></div>
          </div>
        </section>
        <section class="panel">
          <h2><em></em>基本信息</h2>
          <div class="meta-list">
            <div><span>公开产品</span><b>1 款</b></div>
            <div><span>源码许可</span><b>MIT</b></div>
            <div><span>服务器</span><b>自建</b></div>
            <div><span>所在地</span><b>河南</b></div>
            <div><span>广告 SDK</span><b>0 个</b></div>
          </div>
        </section>
        <section class="panel">
          <h2><em></em>站点</h2>
          <div class="meta-list">
            <div><span>门户</span><b>natity.org</b></div>
            <div><span>下载站</span><b>tt.natity.org</b></div>
          </div>
        </section>
      </aside>
    </div>
""".replace("{gh}", GH).replace("{gitee}", GITEE)

# ---------------- 联系 ----------------
contact_body = """
    <section class="panel">
      <h2><em></em>关注与联系</h2>
      <p class="lead" style="margin-bottom:18px">所有账号都是同一套内容，挑你常用的关注就行。</p>

      <div class="social">
        <a href="{qq}" target="_blank" rel="noopener">
          <i style="background:#12b7f5">Q</i>
          <span><span class="b">官方 QQ 群</span><span class="s">1101964816 · 反馈与公告</span></span>
        </a>

        <a href="{bili}" target="_blank" rel="noopener">
          <i style="background:#fb7299">B</i>
          <span><span class="b">哔哩哔哩</span><span class="s">space.bilibili.com/3546746093308493</span></span>
        </a>

        <a href="{ks}" target="_blank" rel="noopener">
          <i style="background:#ff5000">K</i>
          <span><span class="b">快手</span><span class="s">kuaishou.com/profile/3xpbfehc3ntttbi</span></span>
        </a>

        <a href="{gh}" target="_blank" rel="noopener">
          <i style="background:#24292f">G</i>
          <span><span class="b">GitHub</span><span class="s">github.com/Natity/TiuTiu</span></span>
        </a>

        <a href="{gitee}" target="_blank" rel="noopener">
          <i style="background:#c71d23">G</i>
          <span><span class="b">Gitee</span><span class="s">gitee.com/Mialow</span></span>
        </a>

        <a href="{mail}">
          <i style="background:#5c6673">✉</i>
          <span><span class="b">邮件</span><span class="s">3944192464@qq.com</span></span>
        </a>
      </div>

      <p class="lead" style="margin-top:18px">
        <b>公司信息</b>　Natity · 河南 · 3944192464@qq.com
      </p>
      <p class="lead" style="margin-top:8px">
        问题反馈建议走 QQ 群或 GitHub Issues，两个地方都会看。安全或隐私相关问题请用邮件。
      </p>
    </section>
""".replace("{qq}", QQGROUP).replace("{bili}", BILI).replace("{ks}", KUAISHOU) \
   .replace("{gh}", GH).replace("{gitee}", GITEE).replace("{mail}", MAIL)

PAGES = {
    "": ("Natity 官方网站 · 独立软件公司",
         "Natity 是一家独立软件公司，对外发布 TiuTiu 即时通讯，安卓与 Windows 双端，820 KB / 68 KB，源码 MIT 公开。",
         "home", home_body),
    "products": ("产品矩阵 · Natity",
         "Natity 的产品：TiuTiu 即时通讯（已上线，820 KB / 68 KB）、TiuTiu 服务端（开源）、站点工具（筹备中）、管理端（内部使用）。",
         "products", products_body),
    "news": ("更新动态 · Natity",
         "Natity 与 TiuTiu 的版本更新记录：5.9.2 图片改 WebP 体积降到 820 KB、Windows 2.8.0 修复 TLS、5.8.0 账号体系调整。",
         "news", news_body),
    "about": ("关于 Natity · 公司与团队",
         "Natity 是一家独立软件公司，由 Mialow 创办，产品覆盖即时通讯、站点工具与内部系统。三条原则：做完再说、能公开就公开、不碰无关数据。",
         "about", about_body),
    "contact": ("联系与关注 · Natity",
         "Natity 官方渠道：QQ 群 1101964816、哔哩哔哩、快手、GitHub、Gitee、邮箱。",
         "contact", contact_body),
}

for slug, (title, desc, active, body) in PAGES.items():
    fname = "index.html" if slug == "" else slug + ".html"
    html = page(slug, title, desc, active if slug != "" else "", body)
    io.open(os.path.join(OUT, fname), "w", encoding="utf-8").write(html)
    print("生成", fname, len(html), "字节")

# robots.txt
robots = """User-agent: *
Allow: /
Disallow: /download/TiuTiuAdmin.apk

Sitemap: https://natity.org/sitemap.xml
"""
io.open(os.path.join(OUT, "robots.txt"), "w", encoding="utf-8").write(robots)

# sitemap.xml
urls = [("", "1.0"), ("products", "0.9"), ("news", "0.8"), ("about", "0.7"), ("contact", "0.7")]
items = []
for s, pri in urls:
    loc = SITE + ("/" if s == "" else "/" + s)
    items.append("""  <url>
    <loc>{loc}</loc>
    <lastmod>2026-12-10</lastmod>
    <changefreq>weekly</changefreq>
    <priority>{pri}</priority>
  </url>""".format(loc=loc, pri=pri))

sitemap = """<?xml version="1.0" encoding="UTF-8"?>
<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
{items}
</urlset>
""".format(items="\n".join(items))
io.open(os.path.join(OUT, "sitemap.xml"), "w", encoding="utf-8").write(sitemap)

print("生成 robots.txt / sitemap.xml")
