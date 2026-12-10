# -*- coding: utf-8 -*-
"""Natity 官网生成器（深色版，参考 bluearchive.cafe 的落地页结构）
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
DL_APK = "https://tt.natity.org/download/TiuTiu.apk"
DL_EXE = "https://tt.natity.org/download/TiuTiu.exe"

CSS = """
  :root{
    --bg:#090b0f; --bg2:#0d1017; --panel:#12161d; --panel2:#161b24;
    --line:rgba(255,255,255,.08); --text:#eef2f8; --sub:#98a4b5;
    --blue:#3b9eff; --blue2:#7cc4ff; --violet:#8b7bff;
  }
  *{margin:0;padding:0;box-sizing:border-box}
  html{scroll-behavior:smooth}
  body{background:var(--bg);color:var(--text);font:15px/1.75 -apple-system,"Segoe UI","Microsoft YaHei",sans-serif;
    -webkit-font-smoothing:antialiased;overflow-x:hidden}
  a{color:inherit;text-decoration:none}
  a:hover{color:var(--blue2)}
  .wrap{max-width:1200px;margin:0 auto;padding:0 22px}

  /* 顶栏 */
  .nav{position:sticky;top:0;z-index:50;background:rgba(9,11,15,.82);
    backdrop-filter:blur(16px);border-bottom:1px solid var(--line)}
  .nav .row{display:flex;align-items:center;height:64px;gap:12px}
  .brand{display:flex;align-items:center;gap:10px;font-size:19px;font-weight:800;letter-spacing:.2px}
  .brand i{width:32px;height:32px;border-radius:9px;background:#fff;color:#090b0f;font-style:normal;
    display:flex;align-items:center;justify-content:center;font-size:18px;font-weight:900}
  .badge{font-size:11px;font-weight:700;color:#8fc9ff;background:rgba(59,158,255,.14);
    border:1px solid rgba(59,158,255,.35);border-radius:999px;padding:2px 9px;margin-left:4px}
  .menu{margin-left:auto;display:flex;gap:30px}
  .menu a{font-size:14.5px;color:var(--sub);position:relative;padding:21px 0}
  .menu a:hover{color:#fff}
  .menu a.on{color:#fff;font-weight:600}
  .menu a.on::after{content:"";position:absolute;left:0;right:0;bottom:0;height:2px;
    background:linear-gradient(90deg,var(--blue),var(--violet));border-radius:2px}

  /* Hero */
  .hero{position:relative;overflow:hidden;padding:104px 0 92px;
    background-image:
      linear-gradient(180deg,rgba(9,11,15,.55) 0%,rgba(9,11,15,.30) 45%,rgba(9,11,15,.92) 100%),
      radial-gradient(900px 460px at 86% 6%,rgba(139,123,255,.20),transparent 62%),
      url("/assets/hero-blue.jpg");
    background-size:auto,auto,cover;
    background-position:center,center,center 30%;
    background-repeat:no-repeat;
  }
  .hero.deep{
    background-image:
      linear-gradient(180deg,rgba(9,11,15,.62) 0%,rgba(9,11,15,.40) 50%,rgba(9,11,15,.94) 100%),
      url("/assets/hero-deep.jpg");
    background-size:auto,cover;
  }
  .hero::before{content:"";position:absolute;inset:0;pointer-events:none;
    background-image:linear-gradient(var(--line) 1px,transparent 1px),
                     linear-gradient(90deg,var(--line) 1px,transparent 1px);
    background-size:64px 64px;opacity:.35;
    mask-image:radial-gradient(ellipse at 50% 0%,#000 0%,transparent 72%)}
  .hero .wrap{position:relative;z-index:2}
  .kicker{display:inline-flex;align-items:center;gap:8px;font-size:12.5px;color:#9dc9ff;
    letter-spacing:2px;border:1px solid rgba(59,158,255,.3);border-radius:999px;
    padding:5px 14px;margin-bottom:26px;background:rgba(59,158,255,.07)}
  .hero h1{font-size:clamp(34px,4.6vw,58px);line-height:1.24;font-weight:800;letter-spacing:-1px}
  .hero h1 .accent{color:var(--blue)}
  .hero p.lead{margin-top:22px;max-width:640px;color:var(--sub);font-size:16px;line-height:1.85}
  .cta{margin-top:34px;display:flex;gap:16px;align-items:center;flex-wrap:wrap}
  .btn{display:inline-flex;align-items:center;gap:9px;height:48px;padding:0 26px;border-radius:11px;
    font-size:15px;font-weight:600;cursor:pointer;border:0;transition:.18s}
  .btn.primary{background:linear-gradient(135deg,#3b9eff,#6aa7ff);color:#04101f;
    box-shadow:0 10px 30px rgba(59,158,255,.28)}
  .btn.primary:hover{transform:translateY(-2px);box-shadow:0 16px 36px rgba(59,158,255,.36);color:#04101f}
  .btn.text{background:transparent;color:#cfd9e6;padding:0 6px}
  .btn.text:hover{color:#fff}
  .btn.line{background:transparent;border:1px solid var(--line);color:#dbe4f0}
  .hero .meta{margin-top:26px;display:flex;gap:26px;flex-wrap:wrap;color:#7c8899;font-size:13px}
  .hero .meta b{color:#cfd9e6;font-weight:600}

  .hero-visual{position:absolute;right:-60px;top:30px;width:min(560px,46vw);
    pointer-events:none;z-index:1;
    mask-image:linear-gradient(90deg,transparent 0%,rgba(0,0,0,.55) 22%,#000 46%);
    -webkit-mask-image:linear-gradient(90deg,transparent 0%,rgba(0,0,0,.55) 22%,#000 46%)}
  .hero-visual img{width:100%;display:block;border-radius:18px;
    transform:perspective(1200px) rotateY(-14deg) rotateZ(-2deg);
    box-shadow:0 40px 80px rgba(0,0,0,.55);opacity:.92}

  .shots{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:16px}
  .shot{background:var(--panel);border:1px solid var(--line);border-radius:14px;overflow:hidden;transition:.2s}
  .shot:hover{transform:translateY(-4px);border-color:rgba(59,158,255,.4)}
  .shot img{width:100%;height:210px;object-fit:cover;object-position:top;display:block}
  .shot .cap{padding:12px 14px}
  .shot .cap b{display:block;font-size:14px;margin-bottom:3px}
  .shot .cap span{color:var(--sub);font-size:12.5px}

  /* 通用区块 */
  section{padding:78px 0}
  section.tight{padding:56px 0}
  .sec-head{margin-bottom:38px}
  .sec-head .tag{color:var(--blue);font-size:12.5px;letter-spacing:2px;font-weight:700}
  .sec-head h2{font-size:clamp(24px,3vw,34px);font-weight:800;letter-spacing:-.4px;margin-top:8px}
  .sec-head p{color:var(--sub);margin-top:10px;max-width:680px;font-size:14.5px}

  .cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:18px}
  .card{background:var(--panel);border:1px solid var(--line);border-radius:16px;padding:26px;
    transition:.2s;position:relative;overflow:hidden}
  .card:hover{transform:translateY(-4px);border-color:rgba(59,158,255,.4);
    background:linear-gradient(180deg,rgba(59,158,255,.09),rgba(59,158,255,.02))}
  .card .ic{width:46px;height:46px;border-radius:13px;display:flex;align-items:center;justify-content:center;
    font-size:20px;font-weight:800;margin-bottom:16px;color:#bfe0ff;
    background:linear-gradient(135deg,rgba(59,158,255,.28),rgba(139,123,255,.16));
    border:1px solid rgba(59,158,255,.28)}
  .card h3{font-size:17px;font-weight:700;margin-bottom:8px;display:flex;align-items:center;gap:8px;flex-wrap:wrap}
  .card p{color:var(--sub);font-size:13.5px;line-height:1.8}
  .card .go{display:inline-block;margin-top:16px;font-size:13px;color:var(--blue2);font-weight:600}
  .pill{font-size:10.5px;border-radius:999px;padding:1px 8px;font-weight:700;letter-spacing:.3px}
  .pill.ok{color:#7ee2b0;background:rgba(60,200,130,.14);border:1px solid rgba(60,200,130,.3)}
  .pill.dev{color:#ffcf8a;background:rgba(240,170,70,.13);border:1px solid rgba(240,170,70,.3)}
  .pill.priv{color:#c7b6ff;background:rgba(139,123,255,.15);border:1px solid rgba(139,123,255,.32)}

  /* 数据条 */
  .stats{display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:1px;
    background:var(--line);border:1px solid var(--line);border-radius:16px;overflow:hidden}
  .stats div{background:var(--bg2);padding:26px;text-align:center}
  .stats b{display:block;font-size:26px;font-weight:800;color:#a8d4ff;letter-spacing:-.5px}
  .stats span{font-size:12.5px;color:var(--sub)}

  /* 时间线 */
  .tl{display:flex;gap:20px;padding:18px 0;border-bottom:1px dashed var(--line)}
  .tl:last-child{border-bottom:0}
  .tl .when{flex:0 0 96px;color:#6d7a8c;font-size:12.5px;padding-top:3px}
  .tl .what b{font-size:15px;display:block;margin-bottom:4px}
  .tl .what span{color:var(--sub);font-size:13.5px}

  /* 社交 */
  .social{display:grid;grid-template-columns:repeat(auto-fit,minmax(250px,1fr));gap:14px}
  .social a{display:flex;align-items:center;gap:14px;padding:18px;border-radius:14px;
    background:var(--panel);border:1px solid var(--line);transition:.18s}
  .social a:hover{transform:translateY(-3px);border-color:rgba(59,158,255,.4)}
  .social i{width:44px;height:44px;border-radius:12px;display:flex;align-items:center;justify-content:center;
    font-size:17px;font-style:normal;font-weight:800;flex:0 0 44px;color:#fff}
  .social .b{display:block;font-size:14.5px;font-weight:700}
  .social .s{display:block;color:var(--sub);font-size:12.5px;word-break:break-all}

  /* 关于 */
  .kv{width:100%;border-collapse:collapse;font-size:14px}
  .kv td{padding:14px 16px;border-bottom:1px solid var(--line);vertical-align:top}
  .kv td:first-child{width:170px;color:#cfd9e6;font-weight:600;white-space:nowrap}
  .kv td:last-child{color:var(--sub)}

  /* 页脚 */
  footer{border-top:1px solid var(--line);padding:40px 0 34px;color:#6d7a8c;font-size:13px;background:#080a0e}
  footer .frow{display:flex;gap:26px;flex-wrap:wrap;justify-content:space-between;align-items:center}
  footer .flinks{display:flex;gap:20px;flex-wrap:wrap}

  @media (max-width:820px){
    .menu{gap:18px;overflow-x:auto}
    .menu a{font-size:13.5px}
    .hero{padding:70px 0 60px}
    .tl .when{flex-basis:76px}
  }
"""


def page(slug, title, desc, active, body):
    canon = SITE + ("/" if slug == "" else "/" + slug)
    nav_items = [("", "首页"), ("products", "产品"), ("news", "动态"), ("about", "关于"), ("contact", "联系")]
    links = []
    for s, t in nav_items:
        href = "/" if s == "" else "/" + s
        cls = ' class="on"' if s == active else ""
        links.append('<a href="{0}"{1}>{2}</a>'.format(href, cls, t))
    links = "\n      ".join(links)

    return """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>{title}</title>
<meta name="description" content="{desc}">
<meta name="keywords" content="Natity,TiuTiu,即时通讯,自建聊天,开源聊天软件,河南">
<link rel="canonical" href="{canon}">
<meta name="robots" content="index,follow,max-image-preview:large">
<meta name="theme-color" content="#090b0f">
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
  "founder": {{ "@type": "Person", "name": "Mialow", "url": "{gh}" }},
  "logo": "https://tt.natity.org/assets/icon-512.png",
  "description": "Natity 是一家独立软件公司，对外发布的产品为 TiuTiu 即时通讯。",
  "address": {{ "@type": "PostalAddress", "addressRegion": "河南", "addressCountry": "CN" }},
  "sameAs": ["{ks}", "{bili}", "{gh}", "{gitee}"],
  "contactPoint": {{ "@type": "ContactPoint", "contactType": "customer support", "email": "3944192464@qq.com" }}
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
  "publisher": {{ "@type": "Organization", "name": "Natity" }}
}}
</script>
<style>{css}</style>
</head>
<body>

<div class="nav">
  <div class="wrap row">
    <a class="brand" href="/"><i>N</i>Natity</a>
    <span class="badge">官方</span>
    <nav class="menu">
      {links}
    </nav>
  </div>
</div>

{body}

<footer>
  <div class="wrap frow">
    <span>© 2026 Natity · 河南 · 3944192464@qq.com</span>
    <span class="flinks">
      <a href="/products">产品</a>
      <a href="https://tt.natity.org/" target="_blank" rel="noopener">下载站</a>
      <a href="{gh}" target="_blank" rel="noopener">GitHub</a>
      <a href="/contact">联系</a>
    </span>
  </div>
</footer>

</body>
</html>
""".format(title=title, desc=desc, canon=canon, site=SITE, ks=KUAISHOU, bili=BILI,
           gh=GH, gitee=GITEE, css=CSS, links=links, body=body)


# ---------------- 首页 ----------------
home = """
<section class="hero">
  <div class="hero-visual" aria-hidden="true">
    <img src="https://tt.natity.org/assets/02-chat-phone.png" alt="TiuTiu 聊天界面">
  </div>
  <div class="wrap">
    <span class="kicker">NATITY · 独立软件公司</span>
    <h1>做<em style="font-style:normal;color:inherit">真正能用</em>的软件<br><span class="accent">自己也在长期使用</span></h1>
    <p class="lead">
      Natity 的产品线覆盖即时通讯、站点工具与内部系统。规模不大，但每款产品都自己天天在用：
      源码公开、安装包带校验值，没做好的功能会直接写明。
    </p>
    <div class="cta">
      <a class="btn primary" href="https://tt.natity.org/download/TiuTiu.apk">
        <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor"
             stroke-width="1.9" stroke-linecap="round" stroke-linejoin="round">
          <path d="M12 4v11"></path><path d="M7 10.5l5 5 5-5"></path><path d="M5 20h14"></path>
        </svg>
        下载客户端
      </a>
      <a class="btn text" href="/products">查看产品 →</a>
    </div>
    <div class="meta">
      <span><b>820 KB</b> 安卓安装包</span>
      <span><b>68 KB</b> Windows 客户端</span>
      <span><b>MIT</b> 源码许可</span>
      <span><b>1.2 秒</b> 消息同步</span>
    </div>
  </div>
</section>

<section class="tight">
  <div class="wrap">
    <div class="stats">
      <div><b>820 KB</b><span>安卓安装包</span></div>
      <div><b>68 KB</b><span>Windows 客户端</span></div>
      <div><b>0</b><span>广告与统计 SDK</span></div>
      <div><b>100%</b><span>数据在自有服务器</span></div>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="sec-head">
      <span class="tag">PRODUCTS</span>
      <h2>产品</h2>
      <p>TiuTiu 是其中之一。标注「内部」的产品不对外提供下载。</p>
    </div>
    <div class="cards">
      <a class="card" href="https://tt.natity.org/" target="_blank" rel="noopener">
        <div class="ic">T</div>
        <h3>TiuTiu 即时通讯 <span class="pill ok">已上线</span></h3>
        <p>安卓与 Windows 双端。群聊、文件、表情包、通知栏、一键更新。</p>
        <span class="go">进入下载站 →</span>
      </a>
      <a class="card" href="{gh}" target="_blank" rel="noopener">
        <div class="ic">⚙</div>
        <h3>TiuTiu 服务端 <span class="pill ok">已上线</span></h3>
        <p>单文件 Python + SQLite，systemd 常驻，随源码公开，可以自建一套。</p>
        <span class="go">看源码 →</span>
      </a>
      <div class="card">
        <div class="ic">▭</div>
        <h3>Natity 站点工具 <span class="pill dev">筹备中</span></h3>
        <p>内部在用的静态站点发布与哈希校验流程，稳定后再考虑公开。</p>
        <span class="go" style="color:#6d7a8c">未公开</span>
      </div>
      <div class="card">
        <div class="ic">🔒</div>
        <h3>TiuTiu 管理端 <span class="pill priv">内部使用</span></h3>
        <p>建号、删除、限时封禁、限时禁言、发布通知。不对外提供下载。</p>
        <span class="go" style="color:#6d7a8c">不公开</span>
      </div>
    </div>
  </div>
</section>

<section style="background:#0b0e14;border-top:1px solid var(--line);border-bottom:1px solid var(--line)">
  <div class="wrap">
    <div class="sec-head">
      <span class="tag">HOW WE WORK</span>
      <h2>三条原则</h2>
    </div>
    <div class="cards">
      <div class="card"><div class="ic">1</div><h3>做完再说</h3>
        <p>没实现的功能不写进宣传页。端到端加密没做完，页面上就写「暂未实现」。</p></div>
      <div class="card"><div class="ic">2</div><h3>能公开就公开</h3>
        <p>源码、校验值、发布记录、已知缺陷，能放出来的都放在外面。</p></div>
      <div class="card"><div class="ic">3</div><h3>不碰无关数据</h3>
        <p>不接广告与统计 SDK；不申请通讯录、短信、定位权限。</p></div>
    </div>
  </div>
</section>
""".replace("{gh}", GH)

# ---------------- 产品 ----------------
products = """
<section class="hero deep" style="padding:80px 0 60px">
  <div class="wrap">
    <span class="kicker">PRODUCTS</span>
    <h1>产品<span class="accent">矩阵</span></h1>
    <p class="lead">TiuTiu 是其中一款。标注「内部」的产品不对外提供下载。</p>
  </div>
</section>

<section class="tight">
  <div class="wrap">
    <div class="cards">
      <a class="card" href="{dlapk}">
        <div class="ic">T</div>
        <h3>TiuTiu 安卓版 <span class="pill ok">已上线</span></h3>
        <p>深色主题、群聊公告、表情包、文件传输，820 KB。注册后自动进官方群。</p>
        <span class="go">下载 APK →</span>
      </a>
      <a class="card" href="{dlexe}">
        <div class="ic">▭</div>
        <h3>TiuTiu 电脑版 <span class="pill ok">已上线</span></h3>
        <p>单个 exe，双击即用，不依赖浏览器。和手机端消息互通。</p>
        <span class="go">下载 exe →</span>
      </a>
      <a class="card" href="{gh}" target="_blank" rel="noopener">
        <div class="ic">⚙</div>
        <h3>TiuTiu 服务端 <span class="pill ok">开源</span></h3>
        <p>单文件 Python + SQLite，部署一台机器就能跑，可自建一套。</p>
        <span class="go">查看源码 →</span>
      </a>
      <div class="card">
        <div class="ic">▦</div>
        <h3>Natity 站点工具 <span class="pill dev">筹备中</span></h3>
        <p>静态站点发布与哈希校验流程，目前只在内部使用。</p>
        <span class="go" style="color:#6d7a8c">未公开</span>
      </div>
      <div class="card">
        <div class="ic">🔒</div>
        <h3>TiuTiu 管理端 <span class="pill priv">内部使用</span></h3>
        <p>建号、封禁、禁言、发布通知。不对外提供下载。</p>
        <span class="go" style="color:#6d7a8c">不公开</span>
      </div>
    </div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="sec-head"><span class="tag">DOWNLOAD</span><h2>下载与校验</h2></div>
    <table class="kv">
      <tr><td>安卓版</td><td><a href="{dlapk}">TiuTiu.apk</a> · 820 KB · Android 7.0 及以上</td></tr>
      <tr><td>电脑版</td><td><a href="{dlexe}">TiuTiu.exe</a> · 68 KB · Windows 7 及以上</td></tr>
      <tr><td>校验值</td><td><a href="https://tt.natity.org/download/hashes.json">hashes.json</a>（SHA-256，构建脚本生成）</td></tr>
      <tr><td>许可</td><td>客户端与服务端源码以 MIT 许可公开</td></tr>
    </table>
  </div>
</section>
""".replace("{dlapk}", DL_APK).replace("{dlexe}", DL_EXE).replace("{gh}", GH)

# ---------------- 动态 ----------------
news = """
<section class="hero deep" style="padding:80px 0 60px">
  <div class="wrap">
    <span class="kicker">CHANGELOG</span>
    <h1>更新<span class="accent">动态</span></h1>
    <p class="lead">所有版本的改动都记录在这里，同时同步到 GitHub Releases。</p>
  </div>
</section>

<section class="tight">
  <div class="wrap">
    <div class="tl"><div class="when">2026-12-10</div>
      <div class="what"><b>官网改版</b><span>深色门户上线，五个独立页面，加入产品矩阵与联系入口。</span></div></div>
    <div class="tl"><div class="when">2026-12-10</div>
      <div class="what"><b>TiuTiu Windows 2.8.0</b><span>修复 TLS 1.2 导致连不上服务器；会话列表与消息气泡重写；邮箱验证码注册；同步间隔 1.5 秒。</span></div></div>
    <div class="tl"><div class="when">2026-12-09</div>
      <div class="what"><b>TiuTiu 5.9.2</b><span>图片改 WebP，安装包 14.3 MB → 820 KB；聊天同步 2 秒 → 1.2 秒；点聊天头像看资料卡。</span></div></div>
    <div class="tl"><div class="when">2026-12-09</div>
      <div class="what"><b>TiuTiu 5.8.0</b><span>账号精简为头像 / 名字 / TiuTiu号 / 密码，登录只认号；邮箱验证码注册与找回密码。</span></div></div>
    <div class="tl"><div class="when">2026-12-08</div>
      <div class="what"><b>4.0 – 4.4 系列</b><span>深色主题与矢量图标、群公告 / 群成员 / 群主转让、官方群自动加入、管理端封禁与禁言。</span></div></div>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="cards">
      <a class="card" href="{gh2}" target="_blank" rel="noopener">
        <div class="ic">⌘</div><h3>GitHub Releases</h3>
        <p>每个版本都有 tag 与安装包，可对照源码提交。</p><span class="go">打开 →</span>
      </a>
      <a class="card" href="{qq}" target="_blank" rel="noopener">
        <div class="ic">Q</div><h3>QQ 群</h3>
        <p>1101964816 · 公告与反馈同步发在群里。</p><span class="go">加入 →</span>
      </a>
    </div>
  </div>
</section>
""".replace("{gh2}", GH + "/releases").replace("{gh}", GH).replace("{qq}", QQGROUP)

# ---------------- 关于 ----------------
about = """
<section class="hero deep" style="padding:80px 0 60px">
  <div class="wrap">
    <span class="kicker">ABOUT</span>
    <h1>关于 <span class="accent">Natity</span></h1>
    <p class="lead">
      Natity 是一家独立软件公司，由 Mialow 创办，位于河南。产品线比较宽：有对外发布的即时通讯，
      也有内部在用的工具。不论大小，判断标准都一样：安装包多大、要什么权限、数据存在哪、出了问题谁负责。
    </p>
  </div>
</section>

<section class="tight">
  <div class="wrap">
    <table class="kv">
      <tr><td>公司</td><td>Natity</td></tr>
      <tr><td>创始人</td><td>Mialow</td></tr>
      <tr><td>所在地</td><td>河南</td></tr>
      <tr><td>公开产品</td><td>TiuTiu 即时通讯（安卓 / Windows）</td></tr>
      <tr><td>源码许可</td><td>MIT</td></tr>
      <tr><td>服务器</td><td>自建</td></tr>
      <tr><td>广告与统计 SDK</td><td>0 个</td></tr>
      <tr><td>联系方式</td><td><a href="mailto:3944192464@qq.com">3944192464@qq.com</a></td></tr>
    </table>
  </div>
</section>

<section>
  <div class="wrap">
    <div class="sec-head"><span class="tag">PRINCIPLES</span><h2>三条原则</h2></div>
    <div class="cards">
      <div class="card"><div class="ic">1</div><h3>做完再说</h3>
        <p>没实现的功能不进宣传页；已知问题写在下载站的说明里，不藏着。</p></div>
      <div class="card"><div class="ic">2</div><h3>能公开就公开</h3>
        <p>源码、校验值、发布记录、服务状态，能放出来的都放在外面。</p></div>
      <div class="card"><div class="ic">3</div><h3>不碰无关数据</h3>
        <p>不接广告与统计 SDK；权限只留必须用的，能不用就不用。</p></div>
    </div>
  </div>
</section>
"""

# ---------------- 联系 ----------------
contact = """
<section class="hero deep" style="padding:80px 0 60px">
  <div class="wrap">
    <span class="kicker">CONTACT</span>
    <h1>关注与<span class="accent">联系</span></h1>
    <p class="lead">所有账号都是同一套内容，挑你常用的关注就行。</p>
  </div>
</section>

<section class="tight">
  <div class="wrap">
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
      <a href="mailto:3944192464@qq.com">
        <i style="background:#4a5563">✉</i>
        <span><span class="b">邮件</span><span class="s">3944192464@qq.com</span></span>
      </a>
    </div>
    <p class="lead" style="margin-top:26px;color:#7c8899;font-size:13.5px">
      公司信息：Natity · 河南 · 3944192464@qq.com　｜　问题反馈建议走 QQ 群或 GitHub Issues，安全与隐私相关问题请用邮件。
    </p>
  </div>
</section>
""".replace("{qq}", QQGROUP).replace("{bili}", BILI).replace("{ks}", KUAISHOU) \
   .replace("{gh}", GH).replace("{gitee}", GITEE)

PAGES = {
    "": ("Natity 官方网站 · 独立软件公司",
         "Natity 是一家独立软件公司，位于河南，创始人 Mialow。对外发布 TiuTiu 即时通讯，安卓 820 KB，Windows 68 KB，源码 MIT 公开。",
         "home", home),
    "products": ("产品矩阵 · Natity",
         "Natity 的产品：TiuTiu 即时通讯（安卓 / Windows）、TiuTiu 服务端（开源）、站点工具（筹备中）、管理端（内部使用）。",
         "products", products),
    "news": ("更新动态 · Natity",
         "Natity 与 TiuTiu 的版本记录：5.9.2 图片改 WebP 降到 820 KB、Windows 2.8.0 修复 TLS、5.8.0 账号体系调整。",
         "news", news),
    "about": ("关于 Natity · 独立软件公司",
         "Natity 是一家独立软件公司，由 Mialow 创办，位于河南。三条原则：做完再说、能公开就公开、不碰无关数据。",
         "about", about),
    "contact": ("联系与关注 · Natity",
         "Natity 官方渠道：QQ 群 1101964816、哔哩哔哩、快手、GitHub、Gitee、邮箱 3944192464@qq.com。",
         "contact", contact),
}

for slug, (title, desc, active, body) in PAGES.items():
    fname = "index.html" if slug == "" else slug + ".html"
    html = page(slug, title, desc, active, body)
    io.open(os.path.join(OUT, fname), "w", encoding="utf-8").write(html)
    print("生成", fname, len(html), "字节")

robots = """User-agent: *
Allow: /
Disallow: /download/TiuTiuAdmin.apk

Sitemap: https://natity.org/sitemap.xml
"""
io.open(os.path.join(OUT, "robots.txt"), "w", encoding="utf-8").write(robots)

items = []
for s, pri in [("", "1.0"), ("products", "0.9"), ("news", "0.8"), ("about", "0.7"), ("contact", "0.7")]:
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
