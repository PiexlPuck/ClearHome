# Privacybeleid — Senioren Launcher (v0.8.8)

## Samenvatting
Senioren Launcher is ontworpen met een "Privacy by Design" aanpak. Wij beheren **geen eigen servers** en verzamelen **geen enkele** vorm van analytics of gebruikersprofielen.

- ❌ **Geen analytics of trackers**: We houden niet bij hoe u de app gebruikt.
- ❌ **Geen advertenties**: De app bevat geen reclame of commerciële SDK's.
- ❌ **Geen cloud-back-up van gevoelige gegevens**: Cloud-back-up (`allowBackup="false"`) en apparaatextractie zijn uitgeschakeld voor uw lokale database (contacten, medicatie, medische noodinfo) en gehashte beheerders-PIN.
- ❌ **Geen data verkoop**: Er wordt nooit data gedeeld met commerciële partijen.
- ✅ **Open Source**: De broncode is volledig transparant en controleerbaar.

## Data Minimalisatie & Externe Diensten (HTTPS)
In het kader van samenwerking met lokale overheden (zoals de stad **Gent**) en zorginstellingen hanteren wij strikte dataminimalisatie:
1. **Weeradvies (`api.open-meteo.com`)**: Om lokaal weer- en veiligheidsadvies te tonen, worden gps-coördinaten vóór verzending afgerond op 2 decimalen (~1,1 km stadsniveau) zodat uw exacte woonadres nooit wordt gedeeld.
2. **Beveiligingsupdates (`api.github.com`)**: De app controleert via HTTPS op nieuwe officiële releases op GitHub en verifieert pakketnaam, versie en handtekening vóór installatie.
3. **Internetradio (`radio-browser.info` & publieke omroepstreams)**: Alleen gebruikt wanneer u zelf radiozenders zoekt of beluistert.

## Externe Communicatie (SMS)
De app reageert alleen op SMS-commando's van door u ingestelde vertrouwde SOS-contactpersonen (met landcode-bewuste E.164 nummercontrole). Gevoelige codes zoals `#PIN` worden automatisch gemaskeerd in het SMS-postvak en lokaal opgeslagen met een gesalte SHA-256 hash.

## GDPR Compliance
Gebruikers hebben volledige controle over hun gegevens en kunnen alle lokaal opgeslagen gegevens op elk moment wissen door de app te verwijderen of de opslag van de app te wissen in de Android-instellingen.

---
*Dit project is ontwikkeld om de digitale kloof voor senioren te verkleinen met respect voor hun privacy.*
