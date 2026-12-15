package com.luokai.luoworldbox.core.civ

/**
 * Reference catalogue for the real periodic table.
 *
 * This is deliberately metadata-only: it does not pretend that an element is a
 * tile, resource deposit, compound, or reaction. World abundance and chemistry
 * are separate simulation layers built on top of this stable atomic identity.
 */
data class ChemicalElement(
    val atomicNumber: Int,
    val symbol: String,
    val name: String,
    val family: String,
    val standardPhase: String,
    val occurrence: String
)

object ChemicalElements {
    private const val DATA = """
1|H|Hydrogen|nonmetal|gas|natural
2|He|Helium|noble_gas|gas|natural
3|Li|Lithium|alkali_metal|solid|natural
4|Be|Beryllium|alkaline_earth|solid|natural
5|B|Boron|metalloid|solid|natural
6|C|Carbon|nonmetal|solid|natural
7|N|Nitrogen|nonmetal|gas|natural
8|O|Oxygen|nonmetal|gas|natural
9|F|Fluorine|halogen|gas|natural
10|Ne|Neon|noble_gas|gas|natural
11|Na|Sodium|alkali_metal|solid|natural
12|Mg|Magnesium|alkaline_earth|solid|natural
13|Al|Aluminium|post_transition_metal|solid|natural
14|Si|Silicon|metalloid|solid|natural
15|P|Phosphorus|nonmetal|solid|natural
16|S|Sulfur|nonmetal|solid|natural
17|Cl|Chlorine|halogen|gas|natural
18|Ar|Argon|noble_gas|gas|natural
19|K|Potassium|alkali_metal|solid|natural
20|Ca|Calcium|alkaline_earth|solid|natural
21|Sc|Scandium|transition_metal|solid|natural
22|Ti|Titanium|transition_metal|solid|natural
23|V|Vanadium|transition_metal|solid|natural
24|Cr|Chromium|transition_metal|solid|natural
25|Mn|Manganese|transition_metal|solid|natural
26|Fe|Iron|transition_metal|solid|natural
27|Co|Cobalt|transition_metal|solid|natural
28|Ni|Nickel|transition_metal|solid|natural
29|Cu|Copper|transition_metal|solid|natural
30|Zn|Zinc|transition_metal|solid|natural
31|Ga|Gallium|post_transition_metal|solid|natural
32|Ge|Germanium|metalloid|solid|natural
33|As|Arsenic|metalloid|solid|natural
34|Se|Selenium|nonmetal|solid|natural
35|Br|Bromine|halogen|liquid|natural
36|Kr|Krypton|noble_gas|gas|natural
37|Rb|Rubidium|alkali_metal|solid|natural
38|Sr|Strontium|alkaline_earth|solid|natural
39|Y|Yttrium|transition_metal|solid|natural
40|Zr|Zirconium|transition_metal|solid|natural
41|Nb|Niobium|transition_metal|solid|natural
42|Mo|Molybdenum|transition_metal|solid|natural
43|Tc|Technetium|transition_metal|solid|trace_natural
44|Ru|Ruthenium|transition_metal|solid|natural
45|Rh|Rhodium|transition_metal|solid|natural
46|Pd|Palladium|transition_metal|solid|natural
47|Ag|Silver|transition_metal|solid|natural
48|Cd|Cadmium|transition_metal|solid|natural
49|In|Indium|post_transition_metal|solid|natural
50|Sn|Tin|post_transition_metal|solid|natural
51|Sb|Antimony|metalloid|solid|natural
52|Te|Tellurium|metalloid|solid|natural
53|I|Iodine|halogen|solid|natural
54|Xe|Xenon|noble_gas|gas|natural
55|Cs|Caesium|alkali_metal|solid|natural
56|Ba|Barium|alkaline_earth|solid|natural
57|La|Lanthanum|lanthanide|solid|natural
58|Ce|Cerium|lanthanide|solid|natural
59|Pr|Praseodymium|lanthanide|solid|natural
60|Nd|Neodymium|lanthanide|solid|natural
61|Pm|Promethium|lanthanide|solid|trace_natural
62|Sm|Samarium|lanthanide|solid|natural
63|Eu|Europium|lanthanide|solid|natural
64|Gd|Gadolinium|lanthanide|solid|natural
65|Tb|Terbium|lanthanide|solid|natural
66|Dy|Dysprosium|lanthanide|solid|natural
67|Ho|Holmium|lanthanide|solid|natural
68|Er|Erbium|lanthanide|solid|natural
69|Tm|Thulium|lanthanide|solid|natural
70|Yb|Ytterbium|lanthanide|solid|natural
71|Lu|Lutetium|lanthanide|solid|natural
72|Hf|Hafnium|transition_metal|solid|natural
73|Ta|Tantalum|transition_metal|solid|natural
74|W|Tungsten|transition_metal|solid|natural
75|Re|Rhenium|transition_metal|solid|natural
76|Os|Osmium|transition_metal|solid|natural
77|Ir|Iridium|transition_metal|solid|natural
78|Pt|Platinum|transition_metal|solid|natural
79|Au|Gold|transition_metal|solid|natural
80|Hg|Mercury|transition_metal|liquid|natural
81|Tl|Thallium|post_transition_metal|solid|natural
82|Pb|Lead|post_transition_metal|solid|natural
83|Bi|Bismuth|post_transition_metal|solid|natural
84|Po|Polonium|post_transition_metal|solid|trace_natural
85|At|Astatine|halogen|unknown|trace_natural
86|Rn|Radon|noble_gas|gas|trace_natural
87|Fr|Francium|alkali_metal|unknown|trace_natural
88|Ra|Radium|alkaline_earth|solid|trace_natural
89|Ac|Actinium|actinide|solid|trace_natural
90|Th|Thorium|actinide|solid|natural
91|Pa|Protactinium|actinide|solid|trace_natural
92|U|Uranium|actinide|solid|natural
93|Np|Neptunium|actinide|solid|trace_natural
94|Pu|Plutonium|actinide|solid|trace_natural
95|Am|Americium|actinide|solid|synthetic
96|Cm|Curium|actinide|solid|synthetic
97|Bk|Berkelium|actinide|solid|synthetic
98|Cf|Californium|actinide|solid|synthetic
99|Es|Einsteinium|actinide|unknown|synthetic
100|Fm|Fermium|actinide|unknown|synthetic
101|Md|Mendelevium|actinide|unknown|synthetic
102|No|Nobelium|actinide|unknown|synthetic
103|Lr|Lawrencium|actinide|unknown|synthetic
104|Rf|Rutherfordium|transition_metal|unknown|synthetic
105|Db|Dubnium|transition_metal|unknown|synthetic
106|Sg|Seaborgium|transition_metal|unknown|synthetic
107|Bh|Bohrium|transition_metal|unknown|synthetic
108|Hs|Hassium|transition_metal|unknown|synthetic
109|Mt|Meitnerium|transition_metal|unknown|synthetic
110|Ds|Darmstadtium|transition_metal|unknown|synthetic
111|Rg|Roentgenium|transition_metal|unknown|synthetic
112|Cn|Copernicium|transition_metal|unknown|synthetic
113|Nh|Nihonium|post_transition_metal|unknown|synthetic
114|Fl|Flerovium|post_transition_metal|unknown|synthetic
115|Mc|Moscovium|post_transition_metal|unknown|synthetic
116|Lv|Livermorium|post_transition_metal|unknown|synthetic
117|Ts|Tennessine|halogen|unknown|synthetic
118|Og|Oganesson|noble_gas|unknown|synthetic
"""

    val all: List<ChemicalElement> = DATA.trimIndent().lines().map { line ->
        val fields = line.split('|')
        require(fields.size == 6) { "Malformed chemical element row: $line" }
        ChemicalElement(
            atomicNumber = fields[0].toInt(),
            symbol = fields[1],
            name = fields[2],
            family = fields[3],
            standardPhase = fields[4],
            occurrence = fields[5]
        )
    }

    private val byNumber = all.associateBy { it.atomicNumber }
    private val bySymbol = all.associateBy { it.symbol }

    fun byAtomicNumber(number: Int): ChemicalElement? = byNumber[number]
    fun bySymbol(symbol: String): ChemicalElement? = bySymbol[symbol]

    /** Returns data-integrity errors; an empty list means all 118 identities are unique and ordered. */
    fun validate(): List<String> {
        val errors = ArrayList<String>()
        if (all.size != 118) errors.add("expected 118 elements, found ${all.size}")
        if (all.map { it.atomicNumber }.toSet().size != all.size) errors.add("duplicate atomic number")
        if (all.map { it.symbol }.toSet().size != all.size) errors.add("duplicate element symbol")
        if (all.map { it.name }.toSet().size != all.size) errors.add("duplicate element name")
        all.forEachIndexed { index, element ->
            if (element.atomicNumber != index + 1) errors.add("atomic number order error at ${element.symbol}")
            if (element.symbol.isBlank() || element.name.isBlank()) errors.add("missing identity at ${element.atomicNumber}")
            if (element.family.isBlank()) errors.add("missing family at ${element.symbol}")
            if (element.standardPhase !in setOf("solid", "liquid", "gas", "unknown")) errors.add("invalid phase at ${element.symbol}")
            if (element.occurrence !in setOf("natural", "trace_natural", "synthetic")) errors.add("invalid occurrence at ${element.symbol}")
        }
        return errors
    }
}
