"""Compone gli screenshot del Play Store (1080x1920) e la copertina (1024x500) con Playwright."""
import base64, json, sys
from pathlib import Path
from playwright.sync_api import sync_playwright

D = Path('/home/claude/shots')
FONT = Path('/home/claude/call2chat/app/src/main/res/font')
OUT = D / 'store'
OUT.mkdir(exist_ok=True)

def b64(p):
    return 'data:image/png;base64,' + base64.b64encode(Path(p).read_bytes()).decode()

def font_face(name, file, weight):
    data = base64.b64encode((FONT / file).read_bytes()).decode()
    return f"@font-face{{font-family:'{name}';src:url(data:font/ttf;base64,{data});font-weight:{weight}}}"

FONTS = ''.join([font_face('G', 'grotesk_bold.ttf', 700), font_face('I', 'inter_regular.ttf', 400),
                 font_face('I', 'inter_semibold.ttf', 600), font_face('I', 'inter_bold.ttf', 700)])

CSS = FONTS + """
*{margin:0;padding:0;box-sizing:border-box}
body{font-feature-settings:'liga' 0,'calt' 0;width:1080px;height:1920px;overflow:hidden;font-family:I;color:#fff;
 background:radial-gradient(circle at 20% 10%,#16d98a 0%,rgba(22,217,138,0) 55%),
 linear-gradient(160deg,#0fb874 0%,#0b6e6a 45%,#0a3a5e 100%);position:relative}
.glow{position:absolute;width:900px;height:900px;border-radius:50%;left:90px;top:760px;
 background:radial-gradient(circle,rgba(255,197,49,.22),rgba(255,197,49,0) 65%)}
h1{font-family:G;font-weight:700;font-size:96px;line-height:1.02;letter-spacing:-2px;text-align:center;margin:120px 70px 0}
h1 em{font-style:normal;color:#FFC531}
p.sub{font-size:44px;line-height:1.25;text-align:center;margin:30px 90px 0;color:rgba(255,255,255,.88)}
.phone{position:absolute;left:100px;top:470px;width:880px;height:1700px;border-radius:96px;background:#05090a;
 padding:22px;box-shadow:0 40px 120px rgba(0,0,0,.55),0 0 0 3px rgba(255,255,255,.12) inset}
.screen{width:100%;height:100%;border-radius:76px;overflow:hidden;position:relative;background:#0A0F0D}
.screen img.shot{width:100%;display:block}
.cam{position:absolute;top:22px;left:50%;width:26px;height:26px;margin-left:-13px;border-radius:50%;background:#000;z-index:5}
/* schermata chiamata */
.call{position:absolute;inset:0;background:radial-gradient(circle at 50% 20%,#24453a,#0b1512 70%);text-align:center}
.call .lbl{margin-top:110px;font-size:30px;color:rgba(255,255,255,.7)}
.call .num{margin-top:18px;font-family:G;font-size:58px}
.call .loc{margin-top:10px;font-size:28px;color:rgba(255,255,255,.6)}
.call .av{width:120px;height:120px;border-radius:50%;margin:30px auto 0;background:#2c4c42;display:flex;align-items:center;justify-content:center}
.btns{position:absolute;top:1330px;left:0;right:0;display:flex;justify-content:space-around}
.btn{width:130px;height:130px;border-radius:50%;display:flex;align-items:center;justify-content:center}
.card{position:absolute;left:20px;right:20px;top:520px}
.card img{width:100%;display:block;filter:drop-shadow(0 20px 40px rgba(0,0,0,.6))}
.badge{position:absolute;right:50px;top:430px;background:#FFC531;color:#0A3A5E;font-family:G;font-size:36px;padding:14px 28px;border-radius:40px;transform:rotate(6deg);box-shadow:0 10px 30px rgba(0,0,0,.35);z-index:6}
"""

PHONE_SVG = '<svg width="56" height="56" viewBox="0 0 24 24" fill="#fff"><path d="M6.6 10.8a15.1 15.1 0 0 0 6.6 6.6l2.2-2.2c.3-.3.7-.4 1-.2 1.1.4 2.3.6 3.6.6.6 0 1 .4 1 1V20c0 .6-.4 1-1 1A17 17 0 0 1 3 4c0-.6.4-1 1-1h3.5c.6 0 1 .4 1 1 0 1.3.2 2.5.6 3.6.1.3 0 .7-.2 1z"/></svg>'

def page(h1, sub, inner, badge=None):
    b = f'<div class="badge">{badge}</div>' if badge else ''
    return f'<html><head><style>{CSS}</style></head><body><div class="glow"></div><h1>{h1}</h1><p class="sub">{sub}</p>{b}<div class="phone"><div class="screen"><div class="cam"></div>{inner}</div></div></body></html>'

def shot(img, y, scale=836/1080):
    return f'<img class="shot" src="{b64(img)}" style="margin-top:{-y*scale}px">'

def call_screen(lang, card):
    t = {'it': ('Chiamata in arrivo', 'Cellulare · Italia'), 'en': ('Incoming call', 'Mobile · Italy'),
         'es': ('Llamada entrante', 'Móvil · Italia'), 'pt': ('Chamada recebida', 'Telemóvel · Itália'),
         'fr': ('Appel entrant', 'Mobile · Italie'), 'de': ('Eingehender Anruf', 'Mobil · Italien')}[lang]
    hang = PHONE_SVG.replace('<svg', '<svg style="transform:rotate(135deg)"')
    return f'''<div class="call"><div class="lbl">{t[0]}</div><div class="num">+39 347 123 4567</div><div class="loc">{t[1]}</div>
      <div class="av"><svg width="64" height="64" viewBox="0 0 24 24" fill="#8fb5a8"><circle cx="12" cy="8" r="4"/><path d="M4 21c0-4.4 3.6-7 8-7s8 2.6 8 7z"/></svg></div>
      <div class="card"><img src="{b64(card)}"></div>
      <div class="btns"><div class="btn" style="background:#e5484d">{hang}</div><div class="btn" style="background:#22c55e">{PHONE_SVG}</div></div></div>'''

TXT = {
 'it': [
  ('Ti chiama uno <em>sconosciuto?</em>', 'Rispondi su WhatsApp con un tocco, mentre squilla.', 'call', None, 'Con un tocco'),
  ('Il tuo messaggio <em>è già pronto</em>', 'Più messaggi pronti, con ora e data che si scrivono da sole.', 'messaggi_full', 1000, None),
  ('Foto, video e <em>listino PDF</em>', 'Partono insieme al messaggio, senza cercarli ogni volta.', 'messaggi_full', 3150, None),
  ('Nessun cliente <em>perso</em>', 'Vedi quante chiamate hanno avuto risposta, giorno per giorno.', 'statistiche_full', 900, None),
  ('Fuori orario? <em>Ci pensa lui</em>', 'Di sera e nel weekend parte il messaggio giusto. Doppia SIM inclusa.', 'orari_full', 1000, None),
  ('Riunione, guida, <em>chi richiama</em>', 'Il messaggio giusto per ogni momento, da solo.', 'situazioni_full', 2792, None),
 ],
 'en': [
  ('Missed an <em>unknown caller?</em>', 'Answer on WhatsApp with one tap, while it rings.', 'call', None, 'One tap'),
  ('Your message, <em>ready to go</em>', 'Multiple ready replies, with time and date filled in for you.', 'messaggi_full', 1000, None),
  ('Photos, video & <em>PDF price list</em>', 'Sent together with your message, every time.', 'messaggi_full', 3150, None),
  ('Never lose <em>a customer</em>', 'See how many calls got a reply, day by day.', 'statistiche_full', 900, None),
  ('After hours? <em>Covered.</em>', 'Evenings and weekends get the right message. Dual SIM ready.', 'orari_full', 1000, None),
  ('Meetings, driving, <em>repeat calls</em>', 'The right message for every moment, automatically.', 'situazioni_full', 2792, None),
 ],
 'es': [
  ('¿Te llama un <em>desconocido?</em>', 'Respóndele por WhatsApp con un toque, mientras suena.', 'call', None, 'Un toque'),
  ('Tu mensaje, <em>ya listo</em>', 'Varios mensajes listos, con hora y fecha automáticas.', 'messaggi_full', 1000, None),
  ('Fotos, vídeo y <em>precios en PDF</em>', 'Salen junto al mensaje, sin buscarlos cada vez.', 'messaggi_full', 3150, None),
  ('Ningún cliente <em>perdido</em>', 'Mira cuántas llamadas recibieron respuesta, día a día.', 'statistiche_full', 900, None),
  ('¿Fuera de horario? <em>Resuelto</em>', 'Por la noche y el fin de semana sale el mensaje correcto. Doble SIM.', 'orari_full', 1000, None),
  ('Reuniones, coche, <em>rellamadas</em>', 'El mensaje adecuado en cada momento, solo.', 'situazioni_full', 2792, None),
 ],
 'pt': [
  ('Liga-lhe um <em>desconhecido?</em>', 'Responda no WhatsApp com um toque, enquanto toca.', 'call', None, 'Um toque'),
  ('A sua mensagem <em>já pronta</em>', 'Várias mensagens prontas, com hora e data automáticas.', 'messaggi_full', 1000, None),
  ('Fotos, vídeo e <em>preçário PDF</em>', 'Seguem com a mensagem, sem os procurar sempre.', 'messaggi_full', 3150, None),
  ('Nenhum cliente <em>perdido</em>', 'Veja quantas chamadas tiveram resposta, dia a dia.', 'statistiche_full', 900, None),
  ('Fora de horas? <em>Tratado</em>', 'À noite e ao fim de semana sai a mensagem certa. Dual SIM.', 'orari_full', 1000, None),
  ('Reuniões, condução, <em>rechamadas</em>', 'A mensagem certa em cada momento, sozinha.', 'situazioni_full', 2792, None),
 ],
 'fr': [
  ('Un appel <em>inconnu ?</em>', 'Répondez sur WhatsApp en un geste, pendant que ça sonne.', 'call', None, 'Un geste'),
  ('Votre message <em>est prêt</em>', 'Plusieurs messages prêts, avec heure et date automatiques.', 'messaggi_full', 1000, None),
  ('Photos, vidéo et <em>tarifs PDF</em>', 'Envoyés avec le message, sans les chercher à chaque fois.', 'messaggi_full', 3150, None),
  ('Aucun client <em>perdu</em>', 'Voyez combien d’appels ont reçu une réponse, jour après jour.', 'statistiche_full', 900, None),
  ('Fermé ? <em>C’est géré</em>', 'Le soir et le week-end, le bon message part. Double SIM.', 'orari_full', 1000, None),
  ('Réunion, volant, <em>rappels</em>', 'Le bon message à chaque moment, tout seul.', 'situazioni_full', 2792, None),
 ],
 'de': [
  ('Unbekannter <em>Anrufer?</em>', 'Antworte per WhatsApp mit einem Tipp, während es klingelt.', 'call', None, 'Ein Tipp'),
  ('Deine Nachricht <em>ist fertig</em>', 'Mehrere fertige Nachrichten, Uhrzeit und Datum automatisch.', 'messaggi_full', 1000, None),
  ('Fotos, Video & <em>Preisliste</em>', 'Gehen mit der Nachricht raus, ohne jedes Mal zu suchen.', 'messaggi_full', 3150, None),
  ('Kein Kunde <em>verloren</em>', 'Sieh Tag für Tag, wie viele Anrufe eine Antwort bekamen.', 'statistiche_full', 900, None),
  ('Geschlossen? <em>Erledigt.</em>', 'Abends und am Wochenende geht die richtige Nachricht raus. Dual-SIM.', 'orari_full', 1000, None),
  ('Termin, Auto, <em>Rückrufe</em>', 'Die passende Nachricht für jeden Moment, automatisch.', 'situazioni_full', 2792, None),
 ],
}

def main(langs):
    with sync_playwright() as pw:
        br = pw.chromium.launch()
        pg = br.new_page(viewport={'width': 1080, 'height': 1920})
        for lang in langs:
            for i, (h1, sub, src, y, badge) in enumerate(TXT[lang], 1):
                if src != 'call':
                    # stessa inquadratura dell'italiano: si sposta della differenza di posizione
                    key = 'att' if i == 3 else ('meet' if src.startswith('situazioni') else 'tabs')
                    pos = lambda l: json.loads((D / f"{l}_{src.replace('_full', '')}_pos.json").read_text())[key]
                    y = y + pos(lang) - pos('it')
                inner = call_screen(lang, D / f'{lang}_scheda.png') if src == 'call' else shot(D / f'{lang}_{src}.png', y)
                pg.set_content(page(h1, sub, inner, badge))
                pg.wait_for_timeout(150)
                pg.screenshot(path=str(OUT / f'{lang}_{i}.png'))
        br.close()

if __name__ == '__main__':
    main(sys.argv[1:] or ['it', 'en'])
