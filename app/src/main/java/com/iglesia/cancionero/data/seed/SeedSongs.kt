package com.iglesia.cancionero.data.seed

import com.iglesia.cancionero.data.db.SongEntity
import com.iglesia.cancionero.domain.SongCategory

/**
 * Traditional public-domain hymns and liturgical texts in Spanish
 * with clean ChordPro chords so the app is immediately useful on first launch.
 */
object SeedSongs {
    fun initialSongs(): List<SongEntity> = listOf(
        SongEntity(
            id = 1,
            number = 1,
            title = "Sublime Gracia",
            author = "John Newton (Tradicional)",
            category = SongCategory.ENTRADA.name,
            originalKey = "G",
            tempoBpm = "72 BPM • 3/4",
            isFavorite = true,
            notes = "Clásico himno de entrada o comunión. Ideal con guitarra arpegiada.",
            lyrics = """
[Estrofa 1]
Su[G]blime gracia [G7]del Se[C]ñor,
que [G]a un pecador sal[D7]vó;
fui [G]ciego mas [G7]hoy veo [C]yo,
per[G]dido y [D7]Él me ha[G]lló.

[Estrofa 2]
Su [G]gracia me en[G7]señó a te[C]mer,
mis [G]dudas ahuyen[D7]tó;
¡oh, [G]cuán precioso [G7]fue a mi [C]ser
cuan[G]do Él me [D7]transfor[G]mó!

[Estrofa 3]
En [G]los peligros [G7]o aflic[C]ción
que [G]yo he tenido a[D7]quí,
su [G]gracia siempre [G7]me li[C]bró
y [G]me guia[D7]rá fe[G]liz.

[Estrofa 4]
Y [G]cuando en Sión por [G7]siglos [C]mil
bri[G]llando esté cual [D7]sol,
yo [G]cantaré por [G7]siempre a[C]llí
su a[G]mor que [D7]me sal[G]vó.
            """.trimIndent()
        ),
        SongEntity(
            id = 2,
            number = 2,
            title = "Señor, Ten Piedad",
            author = "Liturgia Tradicional",
            category = SongCategory.PERDON.name,
            originalKey = "Em",
            tempoBpm = "76 BPM • 4/4",
            notes = "Canto penitencial sencillo en tono menor.",
            lyrics = """
[Estrofa 1]
Se[Em]ñor, ten pie[Am]dad de no[B7]so[Em]tros,
Se[C]ñor, ten pie[D]dad de no[Em]sotros.

[Estrofa 2]
[G]Cristo, ten pie[D]dad de no[Em]sotros,
[C]Cristo, ten pie[D]dad de no[B7]sotros.

[Estrofa 3]
Se[Em]ñor, ten pie[Am]dad de no[B7]so[Em]tros,
Se[C]ñor, ten pie[D]dad de no[Em]sotros.
            """.trimIndent()
        ),
        SongEntity(
            id = 3,
            number = 3,
            title = "Gloria a Dios en el Cielo",
            author = "Texto Litúrgico",
            category = SongCategory.GLORIA.name,
            originalKey = "D",
            tempoBpm = "96 BPM • 4/4",
            notes = "Arreglo ágil para coro y asamblea.",
            lyrics = """
[Coro]
[D]Gloria a Dios en el [G]cie[A]lo,
y en la [D]tierra [Bm]paz a los [Em]hombres [A]que ama el Se[D]ñor.

[Estrofa 1]
Por [D]tu inmensa [G]gloria te ala[A]bamos,
te bende[Bm]cimos, te ado[F#m]ramos,
te glori[G]ficamos, te [Em]damos [A]gracias.

[Estrofa 2]
Se[D]ñor Dios, [G]Rey celes[A]tial,
Dios [Bm]Padre todo[F#m]poderoso.
Señor, Hijo [G]único, [Em]Jesu[A]cristo.

[Estrofa 3]
Porque [D]sólo Tú eres [G]Santo, sólo [A]Tú Señor,
sólo [Bm]Tú Altísimo, [F#m]Jesucristo,
con el Es[G]píritu [Em]Santo en la [A]gloria de Dios [D]Padre. A[G]mén.[D]
            """.trimIndent()
        ),
        SongEntity(
            id = 4,
            number = 4,
            title = "¡Santo, Santo, Santo!",
            author = "Reginald Heber / John B. Dykes",
            category = SongCategory.SANTO.name,
            originalKey = "D",
            tempoBpm = "84 BPM • 4/4",
            isFavorite = true,
            notes = "Himno clásico trinitario (Nicea). Muy solemne para coro.",
            lyrics = """
[Estrofa 1]
¡[D]Santo, [Bm]Santo, [A]Santo! Se[D]ñor om[G]nipo[D]tente,
[D]siempre el [Bm]labio [F#m]mío lo[E]ores te da[A]rá.
¡[D]Santo, [Bm]Santo, [A]Santo! Te a[D]doro [G]reve[D]rente,
[Bm]Dios en tres Per[G]so[D]nas, ben[Em]dita [A7]Trini[D]dad.

[Estrofa 2]
¡[D]Santo, [Bm]Santo, [A]Santo! En [D]numeroso [G]co[D]ro,
[D]santos [Bm]esco[F#m]gidos te a[E]doran sin ce[A]sar;
[D]de ale[Bm]gría [A]llenos y [D]sus co[G]ronas [D]de oro
[Bm]rinden ante el [G]tro[D]no y el [Em]crista[A7]lino [D]mar.

[Estrofa 3]
¡[D]Santo, [Bm]Santo, [A]Santo! La [D]gloria de tu [G]nom[D]bre
[D]vemos [Bm]en tus [F#m]obras en [E]cielo, tierra y [A]mar.
¡[D]Santo, [Bm]Santo, [A]Santo! Te a[D]dora todo [G]hom[D]bre,
[Bm]Dios en tres Per[G]so[D]nas, ben[Em]dita [A7]Trini[D]dad.
            """.trimIndent()
        ),
        SongEntity(
            id = 5,
            number = 5,
            title = "Salmo 23 - El Señor Es Mi Pastor",
            author = "Salmo Tradicional",
            category = SongCategory.SALMO_ALELUYA.name,
            originalKey = "G",
            tempoBpm = "74 BPM • 4/4",
            notes = "Canto responsorial sereno para salmo o comunión.",
            lyrics = """
[Coro]
[G]El Señor es [D]mi pas[Em]tor,
[C]nada me [Am]falta[D]rá;
[G]en verdes [D]prados me [Em]hace descan[C]sar,
[G]junto a [D]aguas de [G]paz.

[Estrofa 1]
[Em]Él renueva [Bm]mi alma,
[C]me guía por [D]sendas de [G]justicia,
[Em]por amor de su [Bm]nombre,
[C]por amor de su [D]nombre.

[Estrofa 2]
[Em]Aunque pase por [Bm]valle oscuro,
[C]no temeré [D]ningún [G]mal,
[Em]porque Tú vas con[Bm]migo,
[C]tu cayado me [D]sosiega.
            """.trimIndent()
        ),
        SongEntity(
            id = 6,
            number = 6,
            title = "Castillo Fuerte Es Nuestro Dios",
            author = "Martín Lutero (Dominio público)",
            category = SongCategory.ALABANZA.name,
            originalKey = "C",
            tempoBpm = "88 BPM • 4/4",
            notes = "Himno tradicional de fortaleza y alabanza.",
            lyrics = """
[Estrofa 1]
Cas[C]tillo [G]fuerte es [Am]nuestro [Em]Dios,
de[F]fensa [C]y buen es[G]cu[C]do.
Con [C]su po[G]der nos [Am]libra[Em]rá
en [F]este [C]trance a[G]gu[C]do.
Con [C]furia y [G]con a[Am]fán,
a[Dm]cósanos Sa[G]tán;
por [C]armas [G]deja [Am]ver
as[F]tucia y [G]gran po[C]der;
cual [F]él no [C]hay en la [G]tie[C]rra.

[Estrofa 2]
Nuestro [C]valor [G]nada [Am]es a[Em]quí,
con [F]él todo es [C]perdi[G]do;
mas [C]por no[G]sotros [Am]pugna[Em]rá
de [F]Dios el [C]Esco[G]gi[C]do.
¿Sa[C]béis quién [G]es? Je[Am]sús,
el [Dm]que venció en la [G]cruz,
Se[C]ñor de [G]Saba[Am]oth,
y [F]pues Él [G]solo es [C]Dios,
Él [F]triunfa en [C]la ba[G]ta[C]lla.
            """.trimIndent()
        ),
        SongEntity(
            id = 7,
            number = 7,
            title = "Roca de la Eternidad",
            author = "Augustus Toplady / Thomas Hastings",
            category = SongCategory.ADORACION.name,
            originalKey = "A",
            tempoBpm = "68 BPM • 3/4",
            notes = "Canto contemplativo para adoración o Viernes Santo.",
            lyrics = """
[Estrofa 1]
[A]Roca de la [D]eterni[A]dad,
[E]fuiste abierta [A]para mí;
[A]sé mi es[D]condede[A]ro fiel,
[E]solo encuentro [A]paz en Ti.
[E]Rico, limpio [A]manantial
[E]en el cual la[A]vado fui.

[Estrofa 2]
[A]Aunque fuese [D]siempre [A]fiel,
[E]aunque llore [A]sin cesar,
[A]del pecado [D]no po[A]dré
[E]justificación lo[A]grar.
[E]Solo en Ti te[A]niendo fe,
[E]deuda tal po[A]dré pagar.

[Estrofa 3]
[A]Mientras tenga [D]que vi[A]vir,
[E]y al instante [A]de expirar,
[A]cuando vaya a [D]respon[A]der
[E]en tu augusto [A]tribunal,
[E]Roca de la [A]eternidad,
[E]sé mi esconde[A]dero fiel.
            """.trimIndent()
        ),
        SongEntity(
            id = 8,
            number = 8,
            title = "Oh Venid, Fieles Todos",
            author = "Adeste Fideles (Tradicional)",
            category = SongCategory.NAVIDAD.name,
            originalKey = "G",
            tempoBpm = "92 BPM • 4/4",
            notes = "Villancico tradicional latino. Se puede tocar un tono abajo (F) para voces graves.",
            lyrics = """
[Estrofa 1]
Oh ve[G]nid, fieles [D]todos,
a[G]legres triun[D]fantes;
ve[Em]nid, oh ve[D]nid a Be[A]lén. [D]
[G]Hoy ha na[Am]cido
el [G]Rey de los [D]ángeles.

[Coro]
[G]Venid, ado[G]remos,
[G]venid, ado[D]remos,
[G]venid, ado[C]remos
a [G]Cristo el [D]Se[G]ñor.

[Estrofa 2]
Can[G]tad con a[D]legría,
[G]coros celes[D]tiales,
re[Em]suene en la [D]tierra lo[A]or. [D]
[G]Gloria en las [Am]alturas
a [G]Dios en el [D]cielo.
            """.trimIndent()
        ),
        SongEntity(
            id = 9,
            number = 9,
            title = "Noche de Paz",
            author = "Joseph Mohr / Franz X. Gruber",
            category = SongCategory.NAVIDAD.name,
            originalKey = "A",
            tempoBpm = "70 BPM • 3/4",
            isFavorite = true,
            notes = "Clásico de Nochebuena en 3/4.",
            lyrics = """
[Estrofa 1]
[A]Noche de paz, noche de amor,
[E]todo duerme en [A]derredor.
[D]Entre los astros que es[A]parcen su luz,
[D]bella anunciando al [A]niñito Jesús,
[E]brilla la estrella de [A]paz,
brilla la [E]estrella de [A]paz.

[Estrofa 2]
[A]Noche de paz, noche de amor,
[E]oye humilde el [A]fiel pastor.
[D]Coros celestes que a[A]nuncian salud,
[D]gracias y glorias en [A]gran plenitud,
[E]por nuestro buen Reden[A]tor,
por nuestro [E]buen Reden[A]tor.
            """.trimIndent()
        ),
        SongEntity(
            id = 10,
            number = 10,
            title = "Te Damos Gracias, Señor",
            author = "Alabanza Comunitaria (Dominio público)",
            category = SongCategory.SALIDA.name,
            originalKey = "C",
            tempoBpm = "102 BPM • 4/4",
            notes = "Canto alegre de envío y despedida.",
            lyrics = """
[Coro]
Te [C]damos gracias, Se[F]ñor,
de [G]todo cora[C]zón;
te [Am]damos gracias, Se[Dm]ñor,
can[G]tamos para [C]Ti.

[Estrofa 1]
A [F]tu nombre da[G]remos gracias
por tu a[C]mor y tu [Am]lealtad;
te lla[Dm]mé y me escu[G]chaste,
aumen[C]taste el valor en mi [C7]alma.

[Estrofa 2]
Te ala[F]bamos, Dios de [G]la vida,
por tu [C]luz en nuestro ca[Am]minar;
danos [Dm]fuerza y ale[G]gría
para [C]ir tu Palabra a anun[C7]ciar.
            """.trimIndent()
        )
    )
}
