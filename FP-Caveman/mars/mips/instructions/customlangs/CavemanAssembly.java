    package mars.mips.instructions.customlangs;
    import mars.simulator.*;
    import mars.mips.hardware.*;
    import mars.*;
    import mars.util.*;
    import mars.assembler.*;
    import mars.mips.instructions.*;
    import mars.mips.instructions.syscalls.SyscallRandIntRange;
    import java.util.*;

/**
 * Caveman Assembly: MIPS for cavemen.
 *
 * Spec (CS240 final project):
 *   - All CAPS for keywords
 *   - Registers $t -> rock   ($t0 = rock0 ... $t9 = rock9)
 *   - Memory is the cave     (lw $t0, 0($t1)  ->  GRAB rock0 FROM cave(rock1 + 0))
 *
 * More rocks for bigger programs: boulder0-7 = $s0-$s7, pebble0-3 = $a0-$a3,
 * meat0-1 = $v0-$v1, PILE = $sp, NOTHING = $zero, HOME = $ra.
 *
 * HOW IT FITS INTO MARS
 * MARS only knows registers that start with '$' and wants every line to start with the
 * instruction name. Caveman lines like "rock0 BE rock1 AND 15" break both rules. To make
 * them work from this one file, every caveman word (rock0..rock9, BE, AND, FROM, cave, ...)
 * is registered as an instruction name. That way the MARS tokenizer sees each word as a
 * known token, any line can start with a rock, and the words pass straight through the
 * assembler. Each instruction's simulate() then reads the words of its own source line,
 * checks the caveman grammar, and does the work.
 *
 * Because rocks are words (not $ registers), MARS does not pack register numbers into the
 * machine code; only numbers and labels are encoded. Grammar mistakes in the filler words
 * (e.g. "IF rock1 SOME rock2 ...") are reported when the line runs.
 */
public class CavemanAssembly extends CustomAssembly{

    // ------------------------------------------------------------------ names ----------
    @Override
    public String getName(){
        return "Caveman Assembly";
    }

    @Override
    public String getDescription(){
        return "UGH. MIPS for cavemen. Rocks hold numbers, the cave holds rocks.";
    }

    // --------------------------------------------------------------- the rocks ---------
    /** rock0-rock7 are $t0-$t7 (registers 8-15); rock8, rock9 are $t8, $t9 (24, 25). */
    private static final int[] ROCK_REGISTERS = {8, 9, 10, 11, 12, 13, 14, 15, 24, 25};
    private static final int ZERO_REGISTER = 0;     // NOTHING
    private static final int RETURN_REGISTER = 31;  // HOME ($ra), filled in by HUNT
    private static final int HI_REGISTER = 33;
    private static final int LO_REGISTER = 34;

    /** Every rock word the caveman knows, mapped to its MIPS register number. */
    private static final Map<String, Integer> ROCKS = new HashMap<String, Integer>();
    /** Rocks that can start a line (be written to by BE), in Help order. */
    private static final List<String> LINE_ROCKS = new ArrayList<String>();
    static {
        for (int i = 0; i < ROCK_REGISTERS.length; i++)
            addRock("rock" + i, ROCK_REGISTERS[i]);     // $t0-$t9: everyday rocks
        // Bigger programs (like Snake) need the rest of the MIPS registers too.
        for (int i = 0; i < 8; i++)
            addRock("boulder" + i, 16 + i);             // $s0-$s7: heavy, stay put across a HUNT
        for (int i = 0; i < 4; i++)
            addRock("pebble" + i, 4 + i);               // $a0-$a3: tossed to a HUNT
        for (int i = 0; i < 2; i++)
            addRock("meat" + i, 2 + i);                 // $v0-$v1: what a HUNT brings back
        addRock("PILE", 29);                            // $sp: top of the rock pile (stack)
        ROCKS.put("NOTHING", ZERO_REGISTER);
        ROCKS.put("HOME", RETURN_REGISTER);
    }

    private static void addRock(String name, int register){
        ROCKS.put(name, register);
        LINE_ROCKS.add(name);
    }

    // ---------------------------------------------------------- line helpers -----------
    /** The words of the statement, without its label and comment. */
    private static String[] words(ProgramStatement statement){
        TokenList tokens = statement.getStrippedTokenList();
        String[] result = new String[tokens.size()];
        for (int i = 0; i < tokens.size(); i++)
            result[i] = tokens.get(i).getValue();
        return result;
    }

    /** Register number for a rock word, or a caveman complaint. */
    private static int rock(ProgramStatement statement, String word) throws ProcessingException{
        Integer reg = ROCKS.get(word);
        if (reg == null)
            throw new ProcessingException(statement,
                "UGH! \"" + word + "\" not a rock. Use rock0-rock9, boulder0-boulder7, "
                + "pebble0-pebble3, meat0-meat1, PILE, NOTHING or HOME.");
        return reg;
    }

    /** True if word i of the line is a number (not a rock or label). */
    private static boolean isNumber(ProgramStatement statement, int i){
        return TokenTypes.isIntegerTokenType(statement.getStrippedTokenList().get(i).getType());
    }

    /** First word of the line, which MARS matched without caring about case, must be CAPS. */
    private static String verb(ProgramStatement statement, String[] w) throws ProcessingException{
        expect(statement, w[0], w[0].toUpperCase());
        return w[0];
    }

    /** Value held by a rock word. */
    private static int value(ProgramStatement statement, String word) throws ProcessingException{
        return RegisterFile.getValue(rock(statement, word));
    }

    /** Checks that a keyword is written exactly (CAPS) where the grammar wants it. */
    private static void expect(ProgramStatement statement, String found, String wanted) throws ProcessingException{
        if (!found.equals(wanted))
            throw new ProcessingException(statement,
                "UGH! Caveman want \"" + wanted + "\" but see \"" + found + "\".");
    }

    private static void expectLength(ProgramStatement statement, String[] w, int length) throws ProcessingException{
        if (w.length != length)
            throw new ProcessingException(statement, "UGH! Caveman not understand this line.");
    }

    /** Same overflow rule as MIPS add/addi/sub. */
    private static int checkedAdd(ProgramStatement statement, int a, int b) throws ProcessingException{
        int sum = a + b;
        if ((a >= 0 && b >= 0 && sum < 0) || (a < 0 && b < 0 && sum >= 0))
            throw new ProcessingException(statement, "UGH! Too many rocks (arithmetic overflow)",
                Exceptions.ARITHMETIC_OVERFLOW_EXCEPTION);
        return sum;
    }

    private static int checkedSub(ProgramStatement statement, int a, int b) throws ProcessingException{
        int diff = a - b;
        if ((a >= 0 && b < 0 && diff < 0) || (a < 0 && b >= 0 && diff >= 0))
            throw new ProcessingException(statement, "UGH! Too many rocks (arithmetic overflow)",
                Exceptions.ARITHMETIC_OVERFLOW_EXCEPTION);
        return diff;
    }

    /** Prints the null-terminated string at address (like syscall 4). */
    private static void yellString(ProgramStatement statement, int address) throws ProcessingException{
        try{
            char ch = (char) Globals.memory.getByte(address);
            while (ch != 0){
                SystemIO.printString(String.valueOf(ch));
                address++;
                ch = (char) Globals.memory.getByte(address);
            }
        } catch (AddressErrorException e){
            throw new ProcessingException(statement, e);
        }
    }

    /** Pads a binary number to the given width. */
    private static String bits(int value, int width){
        String s = Integer.toBinaryString(value);
        while (s.length() < width)
            s = "0" + s;
        return s;
    }

    // ------------------------------------------------- shared simulation code ----------
    /**
     * Every line that starts with a rock lands here:
     *   rockN BE rockA AND 15             (addi)
     *   rockN BE rockA AND rockB          (add)
     *   rockN BE rockA TAKE AWAY rockB    (sub)
     *   rockN BE rockA SMALLER rockB?     (slt)   also: SMALLER rockB ?
     *   rockN BE rockA LEFTOVER 15        (rem)   also: LEFTOVER rockB
     */
    private static final SimulationCode ROCK_LINE = new SimulationCode(){
        public void simulate(ProgramStatement statement) throws ProcessingException{
            String[] w = words(statement);
            int dest = rock(statement, w[0]);
            if (w.length < 3)
                throw new ProcessingException(statement, "UGH! Caveman not understand this line.");
            expect(statement, w[1], "BE");
            int result;

            if (w.length == 3){
                int v = isNumber(statement, 2) ? statement.getOperands()[0]      // li
                                               : value(statement, w[2]);         // move
                RegisterFile.updateRegister(dest, v);
                return;
            }
            int a = value(statement, w[2]);

            if (w.length == 5 && !w[3].equals("SMALLER")){
                // rockN BE rockA <word> number-or-rock
                boolean num = isNumber(statement, 4);
                int b = num ? statement.getOperands()[0] : value(statement, w[4]);
                int signed = num ? b << 16 >> 16 : b;      // addi-style number
                int unsigned = num ? b & 0xFFFF : b;       // andi/ori/xori-style number
                String op = w[3];
                if (op.equals("AND")){
                    result = checkedAdd(statement, a, signed);                      // add, addi
                } else if (op.equals("LEFTOVER") || op.equals("SHARE")){
                    if (signed == 0)
                        throw new ProcessingException(statement,
                            "UGH! Caveman cannot share rocks between NOTHING (divide by zero).",
                            Exceptions.ARITHMETIC_OVERFLOW_EXCEPTION);
                    // sign follows a, same as MIPS rem; quotient rounds toward 0 like div
                    result = op.equals("LEFTOVER") ? a % signed : a / signed;      // rem, div
                } else if (op.equals("KEEP")){
                    result = a & unsigned;                                         // and, andi
                } else if (op.equals("GLUE")){
                    result = a | unsigned;                                         // or, ori
                } else if (op.equals("FLIP")){
                    result = a ^ unsigned;                                         // xor, xori
                } else if (op.equals("GROW")){
                    result = a << (b & 31);                                        // sll, sllv
                } else if (op.equals("SHRINK")){
                    result = a >>> (b & 31);                                       // srl, srlv
                } else if (op.equals("HALVE")){
                    result = a >> (b & 31);                                        // sra, srav
                } else{
                    throw new ProcessingException(statement, AFTER_BE);
                }
            } else if (w.length == 5 && w[3].equals("SMALLER") && w[4].endsWith("?")){
                String b = w[4].substring(0, w[4].length() - 1);           // slt, "rock2?"
                result = (a < value(statement, b)) ? 1 : 0;
            } else if (w.length == 6 && w[3].equals("SMALLER") && w[5].equals("?")){
                result = (a < value(statement, w[4])) ? 1 : 0;             // slt, "rock2 ?"
            } else if (w.length == 6 && w[3].equals("TAKE")){
                expect(statement, w[4], "AWAY");
                result = checkedSub(statement, a, value(statement, w[5])); // sub
            } else{
                throw new ProcessingException(statement, AFTER_BE);
            }
            RegisterFile.updateRegister(dest, result);
        }
    };

    private static final String AFTER_BE = "UGH! After BE, caveman want a number, AND, TAKE AWAY, "
        + "SMALLER, LEFTOVER, SHARE, KEEP, GLUE, FLIP, GROW, SHRINK or HALVE.";

    /**
     * Every IF line lands here:
     *   IF a SAME b RUN TO label          (beq)    IF a NOT SAME b ...       (bne)
     *   IF a SMALLER b RUN TO label       (blt)    IF a NOT SMALLER b ...    (bge)
     * b can be a rock or a number.
     */
    private static final SimulationCode IF_LINE = new SimulationCode(){
        public void simulate(ProgramStatement statement) throws ProcessingException{
            String[] w = words(statement);
            expect(statement, w[0], "IF");
            boolean not = w.length == 8;
            if (w.length != 7 && !not)
                throw new ProcessingException(statement, "UGH! Caveman not understand this line.");
            if (not)
                expect(statement, w[2], "NOT");
            int i = not ? 3 : 2;                 // where SAME / SMALLER sits
            String op = w[i];
            if (!op.equals("SMALLER"))
                expect(statement, op, "SAME");
            expect(statement, w[i + 2], "RUN");
            expect(statement, w[i + 3], "TO");

            int[] operands = statement.getOperands();
            boolean num = isNumber(statement, i + 1);
            int a = value(statement, w[1]);
            int b = num ? operands[0] << 16 >> 16 : value(statement, w[i + 1]);
            int offset = num ? operands[1] : operands[0];
            boolean yes = op.equals("SAME") ? a == b : a < b;
            if (yes != not)
                Globals.instructionSet.processBranch(offset);
        }
    };

    /**
     * Every cave line lands here:
     *   GRAB rock0 FROM cave(rock1 + 4)   (lw)     PICK rock0 FROM cave(...)  (lb)
     *   STASH rock0 IN cave(rock1 + 4)    (sw)     DROP rock0 IN cave(...)    (sb)
     * The offset can be a number or a label: cave(rock1 + grid) is MIPS grid($t1).
     */
    private static final SimulationCode CAVE_LINE = new SimulationCode(){
        public void simulate(ProgramStatement statement) throws ProcessingException{
            String[] w = words(statement);
            String verb = verb(statement, w);
            expectLength(statement, w, 9);
            boolean load = verb.equals("GRAB") || verb.equals("PICK");
            expect(statement, w[2], load ? "FROM" : "IN");
            expect(statement, w[3], "cave");
            int address = value(statement, w[5]) + statement.getOperands()[0];
            try{
                if (verb.equals("GRAB"))
                    RegisterFile.updateRegister(rock(statement, w[1]), Globals.memory.getWord(address));
                else if (verb.equals("PICK"))
                    RegisterFile.updateRegister(rock(statement, w[1]),
                        Globals.memory.getByte(address) << 24 >> 24);
                else if (verb.equals("STASH"))
                    Globals.memory.setWord(address, value(statement, w[1]));
                else
                    Globals.memory.setByte(address, value(statement, w[1]) & 0xFF);
            } catch (AddressErrorException e){
                throw new ProcessingException(statement, e);
            }
        }
    };

    /** Filler words are only parts of other lines; running one alone is an error. */
    private static final SimulationCode FILLER = new SimulationCode(){
        public void simulate(ProgramStatement statement) throws ProcessingException{
            throw new ProcessingException(statement,
                "UGH! \"" + words(statement)[0] + "\" is caveman word, not caveman action.");
        }
    };

    // ------------------------------------------------------------ instructions ---------
    private void add(String example, String description, BasicInstructionFormat format,
                     String mask, SimulationCode code){
        instructionList.add(new BasicInstruction(example, description, format, mask, code));
    }

    @Override
    protected void populate(){

        // ===== The spec table =========================================================

        // lw / sw from the spec, plus lb / sb (PICK / DROP) for bytes. Each one takes a
        // number offset, cave(rock1 + 4), or a label offset, cave(rock1 + grid).
        String[][] caveLines = {
            // verb,   word,   MIPS, opcode,   what it does
            {"GRAB",  "FROM", "lw", "100011", "rock0 = word in the cave at"},
            {"STASH", "IN",   "sw", "101011", "put rock0 (a word) in the cave at"},
            {"PICK",  "FROM", "lb", "100000", "rock0 = byte in the cave at"},
            {"DROP",  "IN",   "sb", "101000", "put the low byte of rock0 in the cave at"},
        };
        for (String[] c : caveLines){
            add(c[0] + " rock0 " + c[1] + " cave(rock1 + -100)",
                c[0] + " : " + c[4] + " (rock1 + number).  MIPS " + c[2] + ".  Keep spaces around +",
                BasicInstructionFormat.I_FORMAT,
                c[3] + " 00000 00000 ffffffffffffffff", CAVE_LINE);
            add(c[0] + " rock0 " + c[1] + " cave(rock1 + label)",
                c[0] + " : " + c[4] + " (rock1 + address of label).  MIPS " + c[2]
                    + " rock0, label(rock1)",
                BasicInstructionFormat.I_FORMAT,
                c[3] + " 00001 00000 ffffffffffffffff", CAVE_LINE);
        }

        // Lines that start with a rock: li, addi, add, sub, slt, rem, div, and, or, xor and
        // shifts. MARS needs one instruction per starting rock and per line shape, so rock0
        // lists every form and the other rocks list the four shapes. All share ROCK_LINE.
        for (int n = 0; n < LINE_ROCKS.size(); n++){
            String r = LINE_ROCKS.get(n);
            String a = (n == 0) ? "rock1" : "rock0";
            String b = (n == 0) ? "rock2" : "rock1";
            String dest = bits(ROCKS.get(r), 5);
            String who = (n == 0) ? "" : "  (" + r + " goes first; same as the rock0 lines)";

            // MARS reports a bad line against the first template with the same first word,
            // so the addi shape stays first (its "out of range" message is the useful one).
            add(r + " BE " + a + " AND -100",
                "BE AND number : " + r + " = " + a + " + number (-32768..32767).  MIPS addi" + who,
                BasicInstructionFormat.I_FORMAT,
                "001000 00000 " + dest + " ffffffffffffffff", ROCK_LINE);
            add(r + " BE 100000",
                "BE number : " + r + " = any 32-bit number.  MIPS li" + who,
                BasicInstructionFormat.I_FORMAT,
                "001101 00000 " + dest + " ffffffffffffffff", ROCK_LINE);
            add(r + " BE " + a,
                "BE : " + r + " = copy of " + a + ".  MIPS move" + who,
                BasicInstructionFormat.R_FORMAT,
                "000000 00000 00000 " + dest + " 00000 100001", ROCK_LINE);
            add(r + " BE " + a + " AND " + b,
                "BE AND : " + r + " = " + a + " + " + b + ".  MIPS add" + who,
                BasicInstructionFormat.R_FORMAT,
                "000000 00000 00000 " + dest + " 00000 100000", ROCK_LINE);
            if (n == 0){
                add(r + " BE " + a + " SMALLER " + b + "?",
                    "BE SMALLER? : " + r + " = 1 if " + a + " < " + b + ", else 0.  MIPS slt",
                    BasicInstructionFormat.R_FORMAT,
                    "000000 00000 00000 " + dest + " 00000 101010", ROCK_LINE);
            }
            add(r + " BE " + a + " TAKE AWAY " + b,
                "BE TAKE AWAY : " + r + " = " + a + " - " + b + ".  MIPS sub" + who,
                BasicInstructionFormat.R_FORMAT,
                "000000 00000 00000 " + dest + " 00000 100010", ROCK_LINE);
            if (n == 0){
                add(r + " BE " + a + " SMALLER " + b + " ?",
                    "BE SMALLER ? : same as SMALLER " + b + "? with a space before the ?.  MIPS slt",
                    BasicInstructionFormat.R_FORMAT,
                    "000000 00000 00000 " + dest + " 00001 101010", ROCK_LINE);
                // Remainder. Same line shapes as AND, so every rock can already use it;
                // these two entries are here so it shows up in Help.
                add(r + " BE " + a + " LEFTOVER 15",
                    "BE LEFTOVER number : " + r + " = what is left after splitting " + a
                        + " into piles of number.  MIPS rem",
                    BasicInstructionFormat.I_FORMAT,
                    "011110 00000 " + dest + " ffffffffffffffff", ROCK_LINE);
                add(r + " BE " + a + " LEFTOVER " + b,
                    "BE LEFTOVER : " + r + " = " + a + " % " + b + ".  MIPS rem",
                    BasicInstructionFormat.R_FORMAT,
                    "000000 00000 00000 " + dest + " 00010 011010", ROCK_LINE);
                // More words with the AND line shape (each also takes a rock instead of
                // the number). Listed once so they show up in Help. Keep these example
                // numbers at 31 or less: MARS treats 32-65535 as "unsigned 16-bit", and
                // that would let AND accept numbers like 32768 that addi can't hold.
                String[][] more = {
                    {"SHARE 10",  "rock1 / 10, rounded toward 0.  MIPS div + mflo"},
                    {"KEEP 15",   "rock1 bitwise-AND 15 (keep only some bits).  MIPS andi / and"},
                    {"GLUE 16",   "rock1 bitwise-OR 16 (glue bits on).  MIPS ori / or"},
                    {"FLIP 1",    "rock1 bitwise-XOR 1 (flip bits).  MIPS xori / xor"},
                    {"GROW 4",    "rock1 shifted left 4.  MIPS sll / sllv"},
                    {"SHRINK 4",  "rock1 shifted right 4, filling with 0.  MIPS srl / srlv"},
                    {"HALVE 1",   "rock1 shifted right 1, keeping the sign.  MIPS sra / srav"},
                };
                for (int k = 0; k < more.length; k++){
                    add(r + " BE " + a + " " + more[k][0],
                        "BE " + more[k][0].split(" ")[0] + " : " + r + " = " + more[k][1],
                        BasicInstructionFormat.I_FORMAT,
                        "011111 " + bits(k, 5) + " " + dest + " ffffffffffffffff", ROCK_LINE);
                }
            }
        }

        // mult $t1, $t2
        add("SMASH rock1 rock2",
            "SMASH : multiply rock1 by rock2.  Low half goes to LO, high half to HI.  MIPS mult (use EAT to get it)",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00000 011000",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 3);
                    expect(statement, w[0], "SMASH");
                    long product = (long) value(statement, w[1]) * (long) value(statement, w[2]);
                    RegisterFile.updateRegister(HI_REGISTER, (int) (product >> 32));
                    RegisterFile.updateRegister(LO_REGISTER, (int) product);
                }
            });

        // beq $t1, $t2, label   and   bne $t1, $t2, label
        // All IF lines share IF_LINE. The second rock can also be a number (MIPS pseudo
        // forms like beq $t0, 2, label). SMALLER lines have the same shapes as SAME lines.
        add("IF rock1 SAME rock2 RUN TO label",
            "IF SAME : if rock1 == rock2, run to label.  MIPS beq",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000100 00000 00000 ffffffffffffffff", IF_LINE);
        add("IF rock1 SAME -100 RUN TO label",
            "IF SAME number : if rock1 == number, run to label.  MIPS beq with a number",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000110 ffffffffff ssssssssssssssss", IF_LINE);
        add("IF rock1 NOT SAME rock2 RUN TO label",
            "IF NOT SAME : if rock1 != rock2, run to label.  MIPS bne",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000101 00000 00000 ffffffffffffffff", IF_LINE);
        add("IF rock1 NOT SAME -100 RUN TO label",
            "IF NOT SAME number : if rock1 != number, run to label.  MIPS bne with a number",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000111 ffffffffff ssssssssssssssss", IF_LINE);
        add("IF rock1 SMALLER rock2 RUN TO label",
            "IF SMALLER : if rock1 < rock2 (or a number), run to label.  MIPS blt",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000001 00000 00001 ffffffffffffffff", IF_LINE);
        add("IF rock1 NOT SMALLER rock2 RUN TO label",
            "IF NOT SMALLER : if rock1 >= rock2 (or a number), run to label.  MIPS bge",
            BasicInstructionFormat.I_BRANCH_FORMAT,
            "000001 00000 00010 ffffffffffffffff", IF_LINE);

        // j label
        add("RUN TO label",
            "RUN TO : jump to label.  MIPS j",
            BasicInstructionFormat.J_FORMAT,
            "000010 ffffffffffffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expect(statement, w[0], "RUN");
                    expect(statement, w[1], "TO");
                    Globals.instructionSet.processJump(
                        (RegisterFile.getProgramCounter() & 0xF0000000) | (statement.getOperands()[0] << 2));
                }
            });

        // jal label
        add("HUNT label",
            "HUNT : go hunt at label, remember the way HOME.  MIPS jal (HOME is $ra)",
            BasicInstructionFormat.J_FORMAT,
            "000011 ffffffffffffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    expect(statement, words(statement)[0], "HUNT");
                    Globals.instructionSet.processReturnAddress(RETURN_REGISTER);
                    Globals.instructionSet.processJump(
                        (RegisterFile.getProgramCounter() & 0xF0000000) | (statement.getOperands()[0] << 2));
                }
            });

        // jr $t1
        add("RUN WHERE rock1 SAY",
            "RUN WHERE SAY : jump to the address in rock1.  MIPS jr.  RUN WHERE HOME SAY returns from HUNT",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00000 001000",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 4);
                    expect(statement, w[0], "RUN");
                    expect(statement, w[1], "WHERE");
                    expect(statement, w[3], "SAY");
                    Globals.instructionSet.processJump(value(statement, w[2]));
                }
            });

        // ===== Extras: not in the spec table, but programs need them =================

        // mflo: without it the result of SMASH is stuck in LO
        add("EAT rock0",
            "EAT : rock0 = what the last SMASH made (low 32 bits).  MIPS mflo",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00000 010010",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 2);
                    expect(statement, w[0], "EAT");
                    RegisterFile.updateRegister(rock(statement, w[1]), RegisterFile.getValue(LO_REGISTER));
                }
            });

        // la: memory lines need an address in a rock
        add("POINT rock0 AT label",
            "POINT AT : rock0 = address of label (find the cave spot).  MIPS la",
            BasicInstructionFormat.I_FORMAT,
            "001111 00000 00000 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 4);
                    expect(statement, w[0], "POINT");
                    expect(statement, w[2], "AT");
                    RegisterFile.updateRegister(rock(statement, w[1]), statement.getOperands()[0]);
                }
            });

        // print integer (syscall 1)
        add("YELL rock0",
            "YELL : print the number in rock0.  syscall 1",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00001 001100",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 2);
                    expect(statement, w[0], "YELL");
                    if (ROCKS.containsKey(w[1])){
                        SystemIO.printString(Integer.toString(value(statement, w[1])));
                        return;
                    }
                    // A label whose name is also a caveman word (MARS matches names without
                    // caring about case, e.g. "smaller" vs SMALLER) lands here: print its string.
                    int address = statement.getSourceMIPSprogram().getLocalSymbolTable()
                                           .getAddressLocalOrGlobal(w[1]);
                    if (address == SymbolTable.NOT_FOUND)
                        throw new ProcessingException(statement,
                            "UGH! \"" + w[1] + "\" not a rock and not a label.");
                    yellString(statement, address);
                }
            });

        // print string (syscall 4)
        add("YELL label",
            "YELL : print the .asciiz string at label.  syscall 4",
            BasicInstructionFormat.I_FORMAT,
            "011101 00000 00100 ffffffffffffffff",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    expect(statement, words(statement)[0], "YELL");
                    yellString(statement, statement.getOperands()[0]);
                }
            });

        // read integer (syscall 5)
        add("HEAR rock0",
            "HEAR : read a number from the keyboard into rock0.  syscall 5",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 00101 001100",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    String[] w = words(statement);
                    expectLength(statement, w, 2);
                    expect(statement, w[0], "HEAR");
                    int dest = rock(statement, w[1]);
                    try{
                        RegisterFile.updateRegister(dest, SystemIO.readInteger(5));
                    } catch (NumberFormatException e){
                        throw new ProcessingException(statement, "UGH! That not a number.",
                            Exceptions.SYSCALL_EXCEPTION);
                    }
                }
            });

        // exit (syscall 10)
        add("SLEEP",
            "SLEEP : caveman done, end the program.  syscall 10",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 01010 001100",
            new SimulationCode(){
                public void simulate(ProgramStatement statement) throws ProcessingException{
                    expect(statement, words(statement)[0], "SLEEP");
                    throw new ProcessingException();   // same as MIPS exit syscall
                }
            });

        // sleep (syscall 32)
        SimulationCode nap = new SimulationCode(){
            public void simulate(ProgramStatement statement) throws ProcessingException{
                String[] w = words(statement);
                expectLength(statement, w, 2);
                expect(statement, w[0], "NAP");
                int ms = isNumber(statement, 1) ? statement.getOperands()[0] : value(statement, w[1]);
                try{
                    Thread.sleep(Math.max(ms, 0));
                } catch (InterruptedException e){ }
            }
        };
        add("NAP 100",
            "NAP : caveman rests for some milliseconds (number or rock).  syscall 32",
            BasicInstructionFormat.I_FORMAT,
            "011011 00000 00000 ffffffffffffffff", nap);
        add("NAP rock0",
            "NAP : caveman rests for rock0 milliseconds.  syscall 32",
            BasicInstructionFormat.R_FORMAT,
            "000000 00000 00000 00000 10000 001100", nap);

        // random int in [0, n) (syscall 42, random stream 0)
        SimulationCode guess = new SimulationCode(){
            public void simulate(ProgramStatement statement) throws ProcessingException{
                String[] w = words(statement);
                expectLength(statement, w, 4);
                expect(statement, w[0], "GUESS");
                expect(statement, w[2], "UNDER");
                int dest = rock(statement, w[1]);
                int bound = isNumber(statement, 3) ? statement.getOperands()[0] : value(statement, w[3]);
                // Use MARS's own random syscall so GUESS gives the same numbers as MIPS
                // syscall 42 with $a0 = 0. It reads $a0/$a1 and answers in $a0, so put
                // those back afterward.
                int keepA0 = RegisterFile.getValue(4), keepA1 = RegisterFile.getValue(5);
                RegisterFile.updateRegister(4, 0);
                RegisterFile.updateRegister(5, bound);
                new SyscallRandIntRange().simulate(statement);
                int result = RegisterFile.getValue(4);
                RegisterFile.updateRegister(4, keepA0);
                RegisterFile.updateRegister(5, keepA1);
                RegisterFile.updateRegister(dest, result);
            }
        };
        add("GUESS rock0 UNDER 100",
            "GUESS UNDER : rock0 = random number from 0 up to (not including) the number or rock.  syscall 42",
            BasicInstructionFormat.I_FORMAT,
            "011100 00000 00000 ffffffffffffffff", guess);
        add("GUESS rock0 UNDER rock1",
            "GUESS UNDER : rock0 = random number from 0 up to (not including) rock1.  syscall 42",
            BasicInstructionFormat.R_FORMAT,
            "011100 00001 00000 0000000000000000", guess);

        // ===== Caveman words ==========================================================
        // MARS only lets a word through the assembler if it is an instruction name, so
        // every word used inside a caveman line is listed here.
        String[][] fillers = {
            {"BE",      "rock0 BE ..."},
            {"AND",     "rock0 BE rock1 AND ..."},
            {"TAKE",    "rock0 BE rock1 TAKE AWAY rock2"},
            {"AWAY",    "rock0 BE rock1 TAKE AWAY rock2"},
            {"SMALLER", "rock0 BE rock1 SMALLER rock2?"},
            {"LEFTOVER","rock0 BE rock1 LEFTOVER 15"},
            {"SHARE",   "rock0 BE rock1 SHARE 10"},
            {"KEEP",    "rock0 BE rock1 KEEP 15"},
            {"GLUE",    "rock0 BE rock1 GLUE 16"},
            {"FLIP",    "rock0 BE rock1 FLIP 1"},
            {"GROW",    "rock0 BE rock1 GROW 4"},
            {"SHRINK",  "rock0 BE rock1 SHRINK 4"},
            {"HALVE",   "rock0 BE rock1 HALVE 1"},
            {"UNDER",   "GUESS rock0 UNDER 100"},
            {"?",       "rock0 BE rock1 SMALLER rock2 ?"},
            {"FROM",    "GRAB rock0 FROM cave(...)"},
            {"IN",      "STASH rock0 IN cave(...)"},
            {"cave",    "GRAB / STASH ... cave(rock1 + 0)"},
            {"SAME",    "IF rock1 SAME rock2 RUN TO label"},
            {"NOT",     "IF rock1 NOT SAME rock2 RUN TO label"},
            {"TO",      "RUN TO label"},
            {"WHERE",   "RUN WHERE rock1 SAY"},
            {"SAY",     "RUN WHERE rock1 SAY"},
            {"AT",      "POINT rock0 AT label"},
            {"NOTHING", "a rock that is always 0 ($zero), e.g. rock0 BE NOTHING AND 5"},
            {"HOME",    "a rock holding the way back from HUNT ($ra), e.g. RUN WHERE HOME SAY"},
        };
        int id = 0;
        for (String[] f : fillers){
            add(f[0], "Caveman word, used in: " + f[1] + ".  Not an action alone",
                BasicInstructionFormat.R_FORMAT,
                "111111 " + bits(id++, 10) + " 0000000000000000", FILLER);
        }
        // rock0? .. rock9? so "SMALLER rock2?" can be written without a space
        for (int n = 0; n < ROCK_REGISTERS.length; n++){
            add("rock" + n + "?", "Caveman word, used in: rock0 BE rock1 SMALLER rock" + n + "?.  Not an action alone",
                BasicInstructionFormat.R_FORMAT,
                "111111 " + bits(id++, 10) + " 0000000000000000", FILLER);
        }
    }
}
