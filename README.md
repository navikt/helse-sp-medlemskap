# helse-sp-medlemskap

Vurderer medlemskapsvilkåret (folketrygdloven kapittel 2) for sykepenger. Hver vurdering lagres og får en egen id, som Spleis bruker for å spørre om resultatet senere. Saksbehandleren kan også vurdere medlemskap manuelt i Speil.

## Hva appen gjør

- Svarer på behovet `Medlemskapsvurdering` fra Spleis med id-en til vurderingen. Finnes det allerede en vurdering for personen og skjæringstidspunktet, svarer appen med den. Hvis ikke, spør appen medlemskapstjenesten (LovMe) gjennom [sparkel-medlemskap](https://github.com/navikt/helse-sparkelapper/tree/main/medlemskap).
- Svarer på behovet `MedlemskapsvurderingResultat` med svaret i vurderingen.
- Tar vare på forhåndsvurderinger fra medlemskapstjenesten. Medlemskapstjenesten vurderer førstegangssøknader fra arbeidstakere når de kommer inn, og tar da hensyn til svarene i søknaden. For arbeidstakere venter appen en kort stund på forhåndsvurderingen før den spør medlemskapstjenesten direkte.
- Lar saksbehandleren se vurderingene og historikken, og vurdere medlemskap manuelt.
- Henter vurderingene Spleis gjorde før appen fantes, og lagrer dem her.

## Integrasjoner

- **Mottar** behov fra Spleis og `person_avstemming` på rapiden, og forhåndsvurderinger fra medlemskapstjenesten på `medlemskap.medlemskapsvurderinger`.
- **Henter** medlemskapsvurderinger fra medlemskapstjenesten gjennom behovet `Medlemskap` på rapiden, og eldre vurderinger fra spleis-api.
- **Sender** løsninger på rapiden. Etter en manuell vurdering sender appen `saksbehandlerhandling` og `endret_medlemskapsvurdering`, som får Spleis til å bruke den nye vurderingen.
- **Svarer** på HTTP-kall fra Speil på vegne av saksbehandleren. Appen sjekker at saksbehandleren har tilgang til personen hos tilgangsmaskinen.

## Moduler

- `sp-medlemskap`: selve appen.
- `migreringer`: Flyway-migreringer for databasen.
- `opprydding-dev`: sletter persondata i dev når det kommer `slett_person` på rapiden.

## Bygg og test

```sh
./gradlew build
```

Testene bruker Testcontainers og trenger Docker.

## Henvendelser

Spørsmål knyttet til koden eller prosjektet kan stilles som issues her på GitHub.

### For Nav-ansatte

Interne henvendelser kan sendes via Slack i kanalen [#sykepenger-værsågod](https://nav-it.slack.com/archives/C019637N90X).
