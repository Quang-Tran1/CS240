import java.util.Scanner;
import java.io.File;
import java.io.PrintWriter;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.TreeSet;

public class Disassembler {

    public static final int DATA_ADDRESS = 0x10010000;
    public static final int TEXT_ADDRESS = 0x00400000;

    public static void main(String[] args) {
        File dataFile = new File("./inputs/fizzbuzz-data.txt");
        File textFile = new File("./inputs/fizzbuzz.mhc-ascii.txt");

        String[] registers = {
            "$zero", "$at", "$v0", "$v1", "$a0", "$a1", "$a2", "$a3",
            "$t0", "$t1", "$t2", "$t3", "$t4", "$t5", "$t6", "$t7",
            "$s0", "$s1", "$s2", "$s3", "$s4", "$s5", "$s6", "$s7",
            "$t8", "$t9", "$k0", "$k1", "$gp", "$sp", "$fp", "$ra"
        };

        HashMap<Integer, String> labels = new HashMap<>();
        ArrayList<String> dataLines = new ArrayList<>();
        ArrayList<Instruction> instructions = new ArrayList<>();
        TreeSet<Integer> textLabelAddresses = new TreeSet<>();

        int labelCounter = 1;
        int textAddressCounter = TEXT_ADDRESS;

        try (Scanner scanner = new Scanner(dataFile)) {
            while (scanner.hasNextLine()) {
                String line = scanner.nextLine();

                if (line.trim().isEmpty()) {
                    continue;
                }

                int colonIndex = line.indexOf(":");
                int address = Integer.decode(line.substring(0, colonIndex));
                String string = line.substring(colonIndex + 2);

                String label = "Label" + labelCounter;
                labelCounter++;
                labels.put(address, label);
                dataLines.add(label + ": .asciiz \"" + string + "\"");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        try (Scanner scanner = new Scanner(textFile)) {
            while (scanner.hasNextLine()) {
                String binary = scanner.nextLine().trim();

                if (binary.isEmpty()) {
                    continue;
                }

                int opcode = Integer.parseInt(binary.substring(0, 6), 2);
                int rs = Integer.parseInt(binary.substring(6, 11), 2);
                int rt = Integer.parseInt(binary.substring(11, 16), 2);
                int rd = Integer.parseInt(binary.substring(16, 21), 2);
                int shamt = Integer.parseInt(binary.substring(21, 26), 2);
                int funct = Integer.parseInt(binary.substring(26, 32), 2);
                int immediate = (short) Integer.parseInt(binary.substring(16, 32), 2);
                int unsignedImmediate = Integer.parseInt(binary.substring(16, 32), 2);
                int target = Integer.parseInt(binary.substring(6, 32), 2);

                String mnemonic = "";
                String[] operands = {};

                if (opcode == 0b000000 && funct == 0b100001) {
                    mnemonic = "addu";
                    operands = new String[] {registers[rd], registers[rs], registers[rt]};
                } else if (opcode == 0b000000 && funct == 0b011010) {
                    mnemonic = "div";
                    operands = new String[] {registers[rs], registers[rt]};
                } else if (opcode == 0b000000 && funct == 0b010000) {
                    mnemonic = "mfhi";
                    operands = new String[] {registers[rd]};
                } else if (opcode == 0b000000 && funct == 0b001100) {
                    mnemonic = "syscall";
                } else if (opcode == 0b001000) {
                    mnemonic = "addi";
                    operands = new String[] {registers[rt], registers[rs], String.valueOf(immediate)};
                } else if (opcode == 0b001001) {
                    mnemonic = "addiu";
                    operands = new String[] {registers[rt], registers[rs], String.valueOf(immediate)};
                } else if (opcode == 0b001101) {
                    mnemonic = "ori";
                    operands = new String[] {registers[rt], registers[rs], String.valueOf(unsignedImmediate)};
                } else if (opcode == 0b001111) {
                    mnemonic = "lui";
                    operands = new String[] {registers[rt], String.valueOf(unsignedImmediate)};
                } else if (opcode == 0b000100) {
                    mnemonic = "beq";
                    int targetAddress = textAddressCounter + 4 + immediate * 4;
                    textLabelAddresses.add(targetAddress);
                    operands = new String[] {registers[rs], registers[rt], String.valueOf(targetAddress)};
                } else if (opcode == 0b000101) {
                    mnemonic = "bne";
                    int targetAddress = textAddressCounter + 4 + immediate * 4;
                    textLabelAddresses.add(targetAddress);
                    operands = new String[] {registers[rs], registers[rt], String.valueOf(targetAddress)};
                } else if (opcode == 0b000010) {
                    mnemonic = "j";
                    int targetAddress = ((textAddressCounter + 4) & 0xF0000000) | (target << 2);
                    textLabelAddresses.add(targetAddress);
                    operands = new String[] {String.valueOf(targetAddress)};
                } else {
                    // keep the raw word so the addresses after it stay correct
                    System.out.println("Unknown instruction: " + binary);
                    mnemonic = ".word";
                    operands = new String[] {String.format("0x%08x", Integer.parseUnsignedInt(binary, 2))};
                }

                instructions.add(new Instruction(textAddressCounter, mnemonic, operands));
                textAddressCounter += 4;
            }

        } catch (Exception e) {
            e.printStackTrace();
        }

        for (int address : textLabelAddresses) {
            labels.put(address, "Label" + labelCounter);
            labelCounter++;
        }

        for (int i = 0; i < instructions.size(); i++) {
            Instruction instruction = instructions.get(i);
            String[] operands = instruction.operands;

            if (instruction.mnemonic.equals("beq") || instruction.mnemonic.equals("bne")) {
                operands[2] = labels.get(Integer.parseInt(operands[2]));
            } else if (instruction.mnemonic.equals("j")) {
                operands[0] = labels.get(Integer.parseInt(operands[0]));
            }
        }

        try (PrintWriter writer = new PrintWriter("./outputs/ReconstructedFizzbuzz.asm")) {
            writer.println(".data");
            for (String dataLine : dataLines) {
                writer.println(dataLine);
            }

            writer.println();
            writer.println(".text");
            for (Instruction instruction : instructions) {
                if (labels.containsKey(instruction.address)) {
                    writer.println();
                    writer.println(labels.get(instruction.address) + ":");
                }
                writer.println((instruction.mnemonic + " " + String.join(", ", instruction.operands)).trim());
            }

            // a label can point just past the last instruction (like Exit:)
            if (labels.containsKey(textAddressCounter)) {
                writer.println();
                writer.println(labels.get(textAddressCounter) + ":");
            }

        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
