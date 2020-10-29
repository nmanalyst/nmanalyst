// Output created by jacc on Tue Jun 03 13:30:38 CEST 2014

package cz.caver.renderer.glfx.parse;


import cz.caver.renderer.glfx.GLFXStates;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;

@SuppressWarnings("fallthrough")
public

class GLFXParser implements GLFXTokens {
    private int yyss = 100;
    private int yytok;
    private int yysp = 0;
    private int[] yyst;
    protected int yyerrno = (-1);
    private Element[] yysv;
    private Element yyrv;

    public boolean parse() {
        int yyn = 0;
        yysp = 0;
        yyst = new int[yyss];
        yyerrno = (-1);
        yysv = new Element[yyss];
        yytok = (token
                 );
    loop:
        for (;;) {
            switch (yyn) {
                case 0:
                    yyst[yysp] = 0;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 139:
                    yyn = yys0();
                    continue;

                case 1:
                    yyst[yysp] = 1;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 140:
                    yyn = yys1();
                    continue;

                case 2:
                    yyst[yysp] = 2;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 141:
                    yyn = yys2();
                    continue;

                case 3:
                    yyst[yysp] = 3;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 142:
                    yyn = yys3();
                    continue;

                case 4:
                    yyst[yysp] = 4;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 143:
                    yyn = yys4();
                    continue;

                case 5:
                    yyst[yysp] = 5;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 144:
                    switch (yytok) {
                        case LB:
                            yyn = yyerr(0, 281);
                            continue;
                        case IDENTIFIER:
                            yyn = 10;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 6:
                    yyst[yysp] = 6;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 145:
                    switch (yytok) {
                        case LB:
                            yyn = yyerr(0, 281);
                            continue;
                        case IDENTIFIER:
                            yyn = 11;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 7:
                    yyst[yysp] = 7;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 146:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 13;
                            continue;
                        case LB:
                            yyn = yyr54();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 8:
                    yyst[yysp] = 8;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 147:
                    switch (yytok) {
                        case LB:
                            yyn = yyerr(0, 281);
                            continue;
                        case IDENTIFIER:
                            yyn = 14;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 9:
                    yyst[yysp] = 9;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 148:
                    switch (yytok) {
                        case LB:
                            yyn = yyerr(0, 281);
                            continue;
                        case IDENTIFIER:
                            yyn = 15;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 10:
                    yyst[yysp] = 10;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 149:
                    switch (yytok) {
                        case LB:
                            yyn = yyr63();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 11:
                    yyst[yysp] = 11;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 150:
                    switch (yytok) {
                        case LB:
                            yyn = 17;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 12:
                    yyst[yysp] = 12;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 151:
                    switch (yytok) {
                        case LB:
                            yyn = 18;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 13:
                    yyst[yysp] = 13;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 152:
                    switch (yytok) {
                        case LB:
                            yyn = yyr53();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 14:
                    yyst[yysp] = 14;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 153:
                    switch (yytok) {
                        case LP:
                            yyn = 19;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 15:
                    yyst[yysp] = 15;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 154:
                    switch (yytok) {
                        case LB:
                            yyn = 20;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 16:
                    yyst[yysp] = 16;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 155:
                    switch (yytok) {
                        case LB:
                            yyn = 21;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 17:
                    yyst[yysp] = 17;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 156:
                    switch (yytok) {
                        case RB:
                            yyn = yyerr(1, 281);
                            continue;
                        case SHADER_TYPE:
                            yyn = 25;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 18:
                    yyst[yysp] = 18;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 157:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 28;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 19:
                    yyst[yysp] = 19;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 158:
                    switch (yytok) {
                        case STORAGET:
                            yyn = 32;
                            continue;
                        case RP:
                        case COMMA:
                            yyn = yyr14();
                            continue;
                        case STORAGEQ:
                            yyn = yyr18();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 20:
                    yyst[yysp] = 20;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 159:
                    switch (yytok) {
                        case RB:
                            yyn = yyerr(1, 281);
                            continue;
                        case PASS:
                            yyn = 36;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 21:
                    yyst[yysp] = 21;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 160:
                    switch (yytok) {
                        case RB:
                            yyn = 37;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 22:
                    yyst[yysp] = 22;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 161:
                    switch (yytok) {
                        case RB:
                            yyn = 38;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 23:
                    yyst[yysp] = 23;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 162:
                    switch (yytok) {
                        case SHADER_TYPE:
                        case RB:
                            yyn = yyr24();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 24:
                    yyst[yysp] = 24;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 163:
                    switch (yytok) {
                        case SHADER_TYPE:
                            yyn = 25;
                            continue;
                        case RB:
                            yyn = yyr22();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 25:
                    yyst[yysp] = 25;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 164:
                    switch (yytok) {
                        case EQUALS:
                            yyn = 40;
                            continue;
                        case LP:
                            yyn = 41;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 26:
                    yyst[yysp] = 26;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 165:
                    switch (yytok) {
                        case SC:
                            yyn = 42;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 27:
                    yyst[yysp] = 27;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 166:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 28;
                            continue;
                        case RB:
                            yyn = 44;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 28:
                    yyst[yysp] = 28;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 167:
                    switch (yytok) {
                        case COLON:
                            yyn = 46;
                            continue;
                        case EQUALS:
                            yyn = 47;
                            continue;
                        case SC:
                        case COMMA:
                            yyn = yyr21();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 29:
                    yyst[yysp] = 29;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 168:
                    switch (yytok) {
                        case RP:
                        case COMMA:
                            yyn = yyr13();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 30:
                    yyst[yysp] = 30;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 169:
                    switch (yytok) {
                        case COMMA:
                            yyn = 48;
                            continue;
                        case RP:
                            yyn = 49;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 31:
                    yyst[yysp] = 31;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 170:
                    switch (yytok) {
                        case STORAGEQ:
                            yyn = 50;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 32:
                    yyst[yysp] = 32;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 171:
                    switch (yytok) {
                        case STORAGEQ:
                            yyn = yyr17();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 33:
                    yyst[yysp] = 33;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 172:
                    switch (yytok) {
                        case PASS:
                        case RB:
                            yyn = yyr35();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 34:
                    yyst[yysp] = 34;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 173:
                    switch (yytok) {
                        case PASS:
                            yyn = 36;
                            continue;
                        case RB:
                            yyn = yyr33();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 35:
                    yyst[yysp] = 35;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 174:
                    switch (yytok) {
                        case RB:
                            yyn = yyr10();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 36:
                    yyst[yysp] = 36;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 175:
                    switch (yytok) {
                        case LB:
                            yyn = 53;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 37:
                    yyst[yysp] = 37;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 176:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = yyerr(2, 281);
                            continue;
                        case SC:
                            yyn = yyr10();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 38:
                    yyst[yysp] = 38;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 177:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = yyerr(2, 281);
                            continue;
                        case SC:
                            yyn = yyr10();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 39:
                    yyst[yysp] = 39;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 178:
                    switch (yytok) {
                        case SHADER_TYPE:
                        case RB:
                            yyn = yyr23();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 40:
                    yyst[yysp] = 40;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 179:
                    switch (yytok) {
                        case RESOURCE:
                            yyn = 57;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 41:
                    yyst[yysp] = 41;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 180:
                    switch (yytok) {
                        case INT:
                            yyn = 58;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 42:
                    yyst[yysp] = 42;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 181:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr59();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 43:
                    yyst[yysp] = 43;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 182:
                    switch (yytok) {
                        case SC:
                            yyn = 59;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 44:
                    yyst[yysp] = 44;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 183:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 28;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 45:
                    yyst[yysp] = 45;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 184:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr57();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 46:
                    yyst[yysp] = 46;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 185:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 62;
                            continue;
                        case INT:
                            yyn = 63;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 47:
                    yyst[yysp] = 47;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 186:
                    switch (yytok) {
                        case FLOAT:
                            yyn = 64;
                            continue;
                        case IDENTIFIER:
                            yyn = 65;
                            continue;
                        case INT:
                            yyn = 66;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 48:
                    yyst[yysp] = 48;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 187:
                    switch (yytok) {
                        case STORAGET:
                            yyn = 32;
                            continue;
                        case STORAGEQ:
                            yyn = yyr18();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 49:
                    yyst[yysp] = 49;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 188:
                    switch (yytok) {
                        case LB:
                            yyn = yyr63();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 50:
                    yyst[yysp] = 50;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 189:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 69;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 51:
                    yyst[yysp] = 51;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 190:
                    switch (yytok) {
                        case PASS:
                        case RB:
                            yyn = yyr34();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 52:
                    yyst[yysp] = 52;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 191:
                    switch (yytok) {
                        case RB:
                            yyn = 70;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 53:
                    yyst[yysp] = 53;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 192:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 73;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 54:
                    yyst[yysp] = 54;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 193:
                    switch (yytok) {
                        case SC:
                            yyn = 74;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 55:
                    yyst[yysp] = 55;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 194:
                    switch (yytok) {
                        case SC:
                            yyn = 75;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 56:
                    yyst[yysp] = 56;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 195:
                    switch (yytok) {
                        case SC:
                            yyn = 76;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 57:
                    yyst[yysp] = 57;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 196:
                    switch (yytok) {
                        case LP:
                            yyn = 77;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 58:
                    yyst[yysp] = 58;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 197:
                    switch (yytok) {
                        case RP:
                            yyn = 78;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 59:
                    yyst[yysp] = 59;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 198:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr58();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 60:
                    yyst[yysp] = 60;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 199:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr56();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 61:
                    yyst[yysp] = 61;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 200:
                    switch (yytok) {
                        case COMMA:
                            yyn = 80;
                            continue;
                        case SC:
                            yyn = yyr10();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 62:
                    yyst[yysp] = 62;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 201:
                    switch (yytok) {
                        case SC:
                        case RP:
                        case COMMA:
                            yyn = yyr20();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 63:
                    yyst[yysp] = 63;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 202:
                    switch (yytok) {
                        case SC:
                        case RP:
                        case COMMA:
                            yyn = yyr19();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 64:
                    yyst[yysp] = 64;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 203:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr61();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 65:
                    yyst[yysp] = 65;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 204:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr60();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 66:
                    yyst[yysp] = 66;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 205:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr62();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 67:
                    yyst[yysp] = 67;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 206:
                    switch (yytok) {
                        case RP:
                        case COMMA:
                            yyn = yyr12();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 68:
                    yyst[yysp] = 68;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 207:
                    switch (yytok) {
                        case LB:
                            yyn = 81;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 69:
                    yyst[yysp] = 69;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 208:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 82;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 70:
                    yyst[yysp] = 70;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 209:
                    yyn = yys70();
                    continue;

                case 71:
                    yyst[yysp] = 71;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 210:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr38();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 72:
                    yyst[yysp] = 72;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 211:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 73;
                            continue;
                        case RB:
                            yyn = 84;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 73:
                    yyst[yysp] = 73;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 212:
                    switch (yytok) {
                        case EQUALS:
                            yyn = 85;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 74:
                    yyst[yysp] = 74;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 213:
                    yyn = yys74();
                    continue;

                case 75:
                    yyst[yysp] = 75;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 214:
                    yyn = yys75();
                    continue;

                case 76:
                    yyst[yysp] = 76;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 215:
                    switch (yytok) {
                        case SHADER_TYPE:
                        case RB:
                            yyn = yyr26();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 77:
                    yyst[yysp] = 77;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 216:
                    switch (yytok) {
                        case STRING:
                            yyn = 86;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 78:
                    yyst[yysp] = 78;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 217:
                    switch (yytok) {
                        case EQUALS:
                            yyn = 87;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 79:
                    yyst[yysp] = 79;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 218:
                    switch (yytok) {
                        case SC:
                            yyn = 88;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 80:
                    yyst[yysp] = 80;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 219:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 28;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 81:
                    yyst[yysp] = 81;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 220:
                    switch (yytok) {
                        case RB:
                            yyn = yyr10();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 82:
                    yyst[yysp] = 82;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 221:
                    switch (yytok) {
                        case COLON:
                            yyn = 46;
                            continue;
                        case EMPTY_ARRAY_BRACKETS:
                            yyn = 92;
                            continue;
                        case RP:
                        case COMMA:
                            yyn = yyr21();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 83:
                    yyst[yysp] = 83;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 222:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr37();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 84:
                    yyst[yysp] = 84;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 223:
                    switch (yytok) {
                        case PASS:
                        case RB:
                            yyn = yyr36();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 85:
                    yyst[yysp] = 85;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 224:
                    switch (yytok) {
                        case BOOL:
                            yyn = 95;
                            continue;
                        case FLOAT:
                            yyn = 96;
                            continue;
                        case IDENTIFIER:
                            yyn = 97;
                            continue;
                        case INT:
                            yyn = 98;
                            continue;
                        case LB:
                            yyn = 99;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 86:
                    yyst[yysp] = 86;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 225:
                    switch (yytok) {
                        case RP:
                            yyn = 100;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 87:
                    yyst[yysp] = 87;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 226:
                    switch (yytok) {
                        case IDENTIFIER:
                            yyn = 101;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 88:
                    yyst[yysp] = 88;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 227:
                    yyn = yys88();
                    continue;

                case 89:
                    yyst[yysp] = 89;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 228:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr55();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 90:
                    yyst[yysp] = 90;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 229:
                    switch (yytok) {
                        case RB:
                            yyn = 102;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 91:
                    yyst[yysp] = 91;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 230:
                    switch (yytok) {
                        case RP:
                        case COMMA:
                            yyn = yyr16();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 92:
                    yyst[yysp] = 92;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 231:
                    switch (yytok) {
                        case COLON:
                            yyn = 46;
                            continue;
                        case RP:
                        case COMMA:
                            yyn = yyr21();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 93:
                    yyst[yysp] = 93;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 232:
                    switch (yytok) {
                        case SC:
                            yyn = 104;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 94:
                    yyst[yysp] = 94;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 233:
                    switch (yytok) {
                        case SC:
                            yyn = 105;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 95:
                    yyst[yysp] = 95;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 234:
                    switch (yytok) {
                        case SC:
                            yyn = 106;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 96:
                    yyst[yysp] = 96;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 235:
                    switch (yytok) {
                        case SC:
                            yyn = 107;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 97:
                    yyst[yysp] = 97;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 236:
                    switch (yytok) {
                        case LP:
                            yyn = 108;
                            continue;
                        case SC:
                            yyn = 109;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 98:
                    yyst[yysp] = 98;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 237:
                    switch (yytok) {
                        case SC:
                            yyn = 110;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 99:
                    yyst[yysp] = 99;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 238:
                    switch (yytok) {
                        case BOOL:
                            yyn = 113;
                            continue;
                        case FLOAT:
                            yyn = 114;
                            continue;
                        case IDENTIFIER:
                            yyn = 115;
                            continue;
                        case INT:
                            yyn = 116;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 100:
                    yyst[yysp] = 100;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 239:
                    switch (yytok) {
                        case SC:
                            yyn = yyr11();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 101:
                    yyst[yysp] = 101;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 240:
                    switch (yytok) {
                        case LP:
                            yyn = 117;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 102:
                    yyst[yysp] = 102;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 241:
                    yyn = yys102();
                    continue;

                case 103:
                    yyst[yysp] = 103;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 242:
                    switch (yytok) {
                        case RP:
                        case COMMA:
                            yyn = yyr15();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 104:
                    yyst[yysp] = 104;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 243:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr43();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 105:
                    yyst[yysp] = 105;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 244:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr44();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 106:
                    yyst[yysp] = 106;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 245:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr40();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 107:
                    yyst[yysp] = 107;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 246:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr41();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 108:
                    yyst[yysp] = 108;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 247:
                    switch (yytok) {
                        case BOOL:
                            yyn = 113;
                            continue;
                        case FLOAT:
                            yyn = 114;
                            continue;
                        case IDENTIFIER:
                            yyn = 115;
                            continue;
                        case INT:
                            yyn = 116;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 109:
                    yyst[yysp] = 109;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 248:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr39();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 110:
                    yyst[yysp] = 110;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 249:
                    switch (yytok) {
                        case IDENTIFIER:
                        case RB:
                            yyn = yyr42();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 111:
                    yyst[yysp] = 111;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 250:
                    switch (yytok) {
                        case RP:
                        case RB:
                        case COMMA:
                            yyn = yyr48();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 112:
                    yyst[yysp] = 112;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 251:
                    switch (yytok) {
                        case COMMA:
                            yyn = 119;
                            continue;
                        case RB:
                            yyn = 120;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 113:
                    yyst[yysp] = 113;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 252:
                    switch (yytok) {
                        case RP:
                        case RB:
                        case COMMA:
                            yyn = yyr50();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 114:
                    yyst[yysp] = 114;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 253:
                    switch (yytok) {
                        case RP:
                        case RB:
                        case COMMA:
                            yyn = yyr51();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 115:
                    yyst[yysp] = 115;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 254:
                    switch (yytok) {
                        case RP:
                        case RB:
                        case COMMA:
                            yyn = yyr49();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 116:
                    yyst[yysp] = 116;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 255:
                    switch (yytok) {
                        case RP:
                        case RB:
                        case COMMA:
                            yyn = yyr52();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 117:
                    yyst[yysp] = 117;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 256:
                    switch (yytok) {
                        case RP:
                            yyn = 121;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 118:
                    yyst[yysp] = 118;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 257:
                    switch (yytok) {
                        case COMMA:
                            yyn = 119;
                            continue;
                        case RP:
                            yyn = 122;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 119:
                    yyst[yysp] = 119;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 258:
                    switch (yytok) {
                        case BOOL:
                            yyn = 113;
                            continue;
                        case FLOAT:
                            yyn = 114;
                            continue;
                        case IDENTIFIER:
                            yyn = 115;
                            continue;
                        case INT:
                            yyn = 116;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 120:
                    yyst[yysp] = 120;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 259:
                    switch (yytok) {
                        case SC:
                            yyn = yyr46();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 121:
                    yyst[yysp] = 121;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 260:
                    switch (yytok) {
                        case SHADER_TYPE:
                        case RB:
                            yyn = yyerr(3, 281);
                            continue;
                        case COLON:
                            yyn = 125;
                            continue;
                        case SC:
                            yyn = yyr28();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 122:
                    yyst[yysp] = 122;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 261:
                    switch (yytok) {
                        case SC:
                            yyn = yyr45();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 123:
                    yyst[yysp] = 123;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 262:
                    switch (yytok) {
                        case RP:
                        case RB:
                        case COMMA:
                            yyn = yyr47();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 124:
                    yyst[yysp] = 124;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 263:
                    switch (yytok) {
                        case SC:
                            yyn = 126;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 125:
                    yyst[yysp] = 125;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 264:
                    switch (yytok) {
                        case GL_FRAGDEPTH:
                            yyn = 129;
                            continue;
                        case STORAGEQ:
                            yyn = 130;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 126:
                    yyst[yysp] = 126;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 265:
                    switch (yytok) {
                        case SHADER_TYPE:
                        case RB:
                            yyn = yyr25();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 127:
                    yyst[yysp] = 127;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 266:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr30();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 128:
                    yyst[yysp] = 128;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 267:
                    switch (yytok) {
                        case COMMA:
                            yyn = 131;
                            continue;
                        case SC:
                            yyn = yyr27();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 129:
                    yyst[yysp] = 129;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 268:
                    switch (yytok) {
                        case LP:
                            yyn = yyr64();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 130:
                    yyst[yysp] = 130;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 269:
                    switch (yytok) {
                        case LP:
                            yyn = yyr64();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 131:
                    yyst[yysp] = 131;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 270:
                    switch (yytok) {
                        case GL_FRAGDEPTH:
                            yyn = 129;
                            continue;
                        case STORAGEQ:
                            yyn = 130;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 132:
                    yyst[yysp] = 132;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 271:
                    switch (yytok) {
                        case LP:
                            yyn = 135;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 133:
                    yyst[yysp] = 133;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 272:
                    switch (yytok) {
                        case LP:
                            yyn = 136;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 134:
                    yyst[yysp] = 134;
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 273:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr29();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 135:
                    yyst[yysp] = 135;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 274:
                    switch (yytok) {
                        case RP:
                            yyn = 137;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 136:
                    yyst[yysp] = 136;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 275:
                    switch (yytok) {
                        case RP:
                            yyn = 138;
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 137:
                    yyst[yysp] = 137;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 276:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr32();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 138:
                    yyst[yysp] = 138;
                    yysv[yysp] = (lexer.getSemantic()
                                 );
                    yytok = (yylex()
                            );
                    if (++yysp>=yyst.length) {
                        yyexpand();
                    }
                case 277:
                    switch (yytok) {
                        case SC:
                        case COMMA:
                            yyn = yyr31();
                            continue;
                    }
                    yyn = 281;
                    continue;

                case 278:
                    return true;
                case 279:
                    yyerror("stack overflow");
                case 280:
                    return false;
                case 281:
                    yyerror("syntax error");
                    return false;
            }
        }
    }

    protected void yyexpand() {
        int[] newyyst = new int[2*yyst.length];
        Element[] newyysv = new Element[2*yyst.length];
        for (int i=0; i<yyst.length; i++) {
            newyyst[i] = yyst[i];
            newyysv[i] = yysv[i];
        }
        yyst = newyyst;
        yysv = newyysv;
    }

    private int yys0() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr2();
        }
        return 281;
    }

    private int yys1() {
        switch (yytok) {
            case ENDINPUT:
                return 278;
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr9();
        }
        return 281;
    }

    private int yys2() {
        switch (yytok) {
            case PASS:
                return yyerr(1, 281);
            case INCLUDE:
                return 4;
            case INTERFACE:
                return 5;
            case PROGRAM:
                return 6;
            case SAMPLER:
                return 7;
            case SHADER:
                return 8;
            case TECHNIQUE:
                return 9;
        }
        return 281;
    }

    private int yys3() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr1();
        }
        return 281;
    }

    private int yys4() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr6();
        }
        return 281;
    }

    private int yys70() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr8();
        }
        return 281;
    }

    private int yys74() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr3();
        }
        return 281;
    }

    private int yys75() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr5();
        }
        return 281;
    }

    private int yys88() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr7();
        }
        return 281;
    }

    private int yys102() {
        switch (yytok) {
            case ENDINPUT:
            case TECHNIQUE:
            case INTERFACE:
            case SHADER:
            case SAMPLER:
            case INCLUDE:
            case PROGRAM:
                return yyr4();
        }
        return 281;
    }

    private int yyr1() { // prog : prog tok
        yysp -= 2;
        return 1;
    }

    private int yyr2() { // prog : /* empty */
        { // Initialization code
    sharedCode.setLength(0);
    sharedCode.append("#line 1\n");
}
        yysv[yysp-=0] = yyrv;
        return 1;
    }

    private int yyr19() { // location : COLON INT
        {
    yyrv = new ShaderElement.Variable.Location(((Element.Literal)yysv[yysp-1]).getLine(), ((Element.Literal)yysv[yysp-1]).getInt());
}
        yysv[yysp-=2] = yyrv;
        return yyplocation();
    }

    private int yyr20() { // location : COLON IDENTIFIER
        {
    yyrv = new ShaderElement.Variable.Location(((Element.Identifier)yysv[yysp-1]).getLine(), ((Element.Identifier)yysv[yysp-1]).getString());
}
        yysv[yysp-=2] = yyrv;
        return yyplocation();
    }

    private int yyr21() { // location : /* empty */
        {
    yyrv = new ShaderElement.Variable.Location();
}
        yysv[yysp-=0] = yyrv;
        return yyplocation();
    }

    private int yyplocation() {
        switch (yyst[yysp-1]) {
            case 82: return 91;
            case 28: return 45;
            default: return 103;
        }
    }

    private int yyr36() { // pass_def : PASS LB pass_state_list RB
        {
    ((PassElement)yysv[yysp-4]).setStates(((PassElement.States)yysv[yysp-2]));
    yyrv = ((PassElement)yysv[yysp-4]);
}
        yysv[yysp-=4] = yyrv;
        switch (yyst[yysp-1]) {
            case 20: return 33;
            default: return 51;
        }
    }

    private int yyr39() { // pass_state : IDENTIFIER EQUALS IDENTIFIER SC
        {
    if (GLFXStates.PROGRAM.equals(((Element.Identifier)yysv[yysp-4]).getString())) {
        ProgramElement program = programs.get(((Element.Identifier)yysv[yysp-2]).getString());
        if (program != null) {
            yyrv = new StateElement.Program(((Element.Identifier)yysv[yysp-4]), program);
        } else {
            yyrv = ERROR_STATE;
            semanticError(((Element.Identifier)yysv[yysp-2]).getLine(), "Undefined program " + ((Element.Identifier)yysv[yysp-2]).getString());
        }
    } else {
        try {
            yyrv = StateElement.newState(((Element.Identifier)yysv[yysp-4]), new ValueElement(((Element.Identifier)yysv[yysp-2])));
        } catch (UnknownStateException | IllegalValueException e) {
            yyrv = ERROR_STATE;
            semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), e.getMessage());
        }
    }
}
        yysv[yysp-=4] = yyrv;
        return yyppass_state();
    }

    private int yyr40() { // pass_state : IDENTIFIER EQUALS BOOL SC
        {
    try {
        yyrv = StateElement.newState(((Element.Identifier)yysv[yysp-4]), new ValueElement(((Element.Literal)yysv[yysp-2])));
    } catch (UnknownStateException | IllegalValueException e) {
        yyrv = ERROR_STATE;
        semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), e.getMessage());
    }
}
        yysv[yysp-=4] = yyrv;
        return yyppass_state();
    }

    private int yyr41() { // pass_state : IDENTIFIER EQUALS FLOAT SC
        {
    try {
        yyrv = StateElement.newState(((Element.Identifier)yysv[yysp-4]), new ValueElement(((Element.Literal)yysv[yysp-2])));
    } catch (UnknownStateException | IllegalValueException e) {
        yyrv = ERROR_STATE;
        semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), e.getMessage());
    }
}
        yysv[yysp-=4] = yyrv;
        return yyppass_state();
    }

    private int yyr42() { // pass_state : IDENTIFIER EQUALS INT SC
        {
    try {
        yyrv = StateElement.newState(((Element.Identifier)yysv[yysp-4]), new ValueElement(((Element.Literal)yysv[yysp-2])));
    } catch (UnknownStateException | IllegalValueException e) {
        yyrv = ERROR_STATE;
        semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), e.getMessage());
    }
}
        yysv[yysp-=4] = yyrv;
        return yyppass_state();
    }

    private int yyr43() { // pass_state : IDENTIFIER EQUALS structure SC
        {
    try {
        yyrv = StateElement.newState(((Element.Identifier)yysv[yysp-4]), ((ValueElement.Structure)yysv[yysp-2]));
    } catch (UnknownStateException | IllegalValueException e) {
        yyrv = ERROR_STATE;
        semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), e.getMessage());
    }
}
        yysv[yysp-=4] = yyrv;
        return yyppass_state();
    }

    private int yyr44() { // pass_state : IDENTIFIER EQUALS vector SC
        {
    try {
        yyrv = StateElement.newState(((Element.Identifier)yysv[yysp-4]), ((ValueElement.Vector)yysv[yysp-2]));
    } catch (UnknownStateException | IllegalValueException e) {
        yyrv = ERROR_STATE;
        semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), e.getMessage());
    }
}
        yysv[yysp-=4] = yyrv;
        return yyppass_state();
    }

    private int yyppass_state() {
        switch (yyst[yysp-1]) {
            case 53: return 71;
            default: return 83;
        }
    }

    private int yyr37() { // pass_state_list : pass_state_list pass_state
        {
    ((PassElement.States)yysv[yysp-2]).addState(((StateElement)yysv[yysp-1]));
    yyrv = ((PassElement.States)yysv[yysp-2]);
}
        yysv[yysp-=2] = yyrv;
        return 72;
    }

    private int yyr38() { // pass_state_list : pass_state
        {
    PassElement.States vars = new PassElement.States(((StateElement)yysv[yysp-1]));
    yyrv = vars;
}
        yysv[yysp-=1] = yyrv;
        return 72;
    }

    private int yyr34() { // passes_list : passes_list pass_def
        {
    ((TechniqueElement.Passes)yysv[yysp-2]).addPass(((PassElement)yysv[yysp-1]));
    yyrv = ((TechniqueElement.Passes)yysv[yysp-2]);
}
        yysv[yysp-=2] = yyrv;
        return 34;
    }

    private int yyr35() { // passes_list : pass_def
        {
    TechniqueElement.Passes passes = new TechniqueElement.Passes(((PassElement)yysv[yysp-1]));
    yyrv = passes;
}
        yysv[yysp-=1] = yyrv;
        return 34;
    }

    private int yyr31() { // layout : STORAGEQ read_parenthesis LP RP
        {
    /* TODO: ostringstream layoutDef;
    layoutDef<<"#line "<<((Element.StorageQualifier)yysv[yysp-4]).lineno<<endl;
    layoutDef<<"layout"<<((Element.Block)yysv[yysp-3]).strs[0]<<' '<<((Element.StorageQualifier)yysv[yysp-4]).strs[0]<<';'<<endl;
    yyrv.strs[0]=layoutDef.str();*/

    StringBuilder layout = new StringBuilder();
    layout.append("#line ").append("TODO: ((Element.StorageQualifier)yysv[yysp-4]).lineno").append("\n");
    layout.append("layout").append("TODO: ((Element.Block)yysv[yysp-3]).strs[0]").append(' ')
            .append("TODO: ((Element.StorageQualifier)yysv[yysp-4]).strs[0]").append(';').append("\n");
}
        yysv[yysp-=4] = yyrv;
        return yyplayout();
    }

    private int yyr32() { // layout : GL_FRAGDEPTH read_parenthesis LP RP
        {
    /* TODO: ostringstream layoutDef;
    layoutDef<<"#line "<<yysv[yysp-4].lineno<<endl;
    layoutDef<<"layout"<<((Element.Block)yysv[yysp-3]).strs[0]<<' '<<"out float "<<yysv[yysp-4].strs[0]<<';'<<endl;
    yyrv.strs[0]=layoutDef.str();*/
}
        yysv[yysp-=4] = yyrv;
        return yyplayout();
    }

    private int yyplayout() {
        switch (yyst[yysp-1]) {
            case 125: return 127;
            default: return 134;
        }
    }

    private int yyr22() { // program_def : shaders_list
        {
    yyrv = ((ProgramElement.Shaders)yysv[yysp-1]);
}
        yysv[yysp-=1] = yyrv;
        return 22;
    }

    private int yyr63() { // read_block : /* empty */
        { /* Read next block */
    yyrv = readBlock('{', '}');
}
        yysv[yysp-=0] = yyrv;
        switch (yyst[yysp-1]) {
            case 10: return 16;
            default: return 68;
        }
    }

    private int yyr64() { // read_parenthesis : /* empty */
        { /* Read parenthesis */
    yyrv = readBlock('(', ')');
}
        yysv[yysp-=0] = yyrv;
        switch (yyst[yysp-1]) {
            case 129: return 132;
            default: return 133;
        }
    }

    private int yyr9() { // read_shared : /* empty */
        { /* Read shared GLSL code */
    sharedCode.append(lexer.getGLSLCode());
}
        yysv[yysp-=0] = yyrv;
        return 2;
    }

    private int yyr10() { // reset : /* empty */
        { /* Reset lexer */
    lexer.reset();
    sharedCode.append("#line ").append(lexer.getLine()).append("\n");
}
        yysv[yysp-=0] = yyrv;
        switch (yyst[yysp-1]) {
            case 61: return 79;
            case 38: return 55;
            case 37: return 54;
            case 35: return 52;
            default: return 90;
        }
    }

    private int yyr11() { // resource_cmd : RESOURCE LP STRING RP
        {
    ((Element.Resource)yysv[yysp-4]).setPath(((Element.Literal)yysv[yysp-2]).getString());
    yyrv = ((Element.Resource)yysv[yysp-4]);
}
        yysv[yysp-=4] = yyrv;
        return 56;
    }

    private int yyr53() { // sampler_class : IDENTIFIER
        {
    /* TODO: yyrv.strs[0]=((Element.Identifier)yysv[yysp-1]).strs[0]; */
}
        yysv[yysp-=1] = yyrv;
        return 12;
    }

    private int yyr54() { // sampler_class : /* empty */
        {
    /* TODO: yyrv.strs[0]=""; */
}
        yysv[yysp-=0] = yyrv;
        return 12;
    }

    private int yyr57() { // sampler_var : IDENTIFIER location
        {
    /* TODO: ostringstream prepend;
    switch(((ShaderElement.Variable.Location)yysv[yysp-1]).rType) {
    case REGISTER_INT:
        prepend<<"layout(binding="<<((ShaderElement.Variable.Location)yysv[yysp-1]).num<<") ";
        break;
    case REGISTER_NAME:
        prepend<<"layout(binding="<<((ShaderElement.Variable.Location)yysv[yysp-1]).strs[0]<<") ";
        break;
    }
    
    yyrv.strs[0]=prepend.str();
    yyrv.strs[1]=((Element.Identifier)yysv[yysp-2]).strs[0]; */
}
        yysv[yysp-=2] = yyrv;
        return yypsampler_var();
    }

    private int yyr60() { // sampler_var : IDENTIFIER EQUALS IDENTIFIER
        {
    /* TODO: yyrv.strs[0]=((Element.Identifier)yysv[yysp-3]).strs[0];
    yyrv.strs[1]=((Element.Identifier)yysv[yysp-1]).strs[0];
    yyrv.samplerParamType=SAMPLER_PARAM_STRING;*/
}
        yysv[yysp-=3] = yyrv;
        return yypsampler_var();
    }

    private int yyr61() { // sampler_var : IDENTIFIER EQUALS FLOAT
        {
    /* TODO: yyrv.strs[0]=((Element.Identifier)yysv[yysp-3]).strs[0];
    yyrv.fnum=((Element.Literal)yysv[yysp-1]).fnum;
    yyrv.samplerParamType=SAMPLER_PARAM_FLOAT;*/
}
        yysv[yysp-=3] = yyrv;
        return yypsampler_var();
    }

    private int yyr62() { // sampler_var : IDENTIFIER EQUALS INT
        {
    /* TODO: yyrv.strs[0]=((Element.Identifier)yysv[yysp-3]).strs[0];
    yyrv.num=((Element.Literal)yysv[yysp-1]).num;
    yyrv.samplerParamType=SAMPLER_PARAM_INT;*/
}
        yysv[yysp-=3] = yyrv;
        return yypsampler_var();
    }

    private int yypsampler_var() {
        switch (yyst[yysp-1]) {
            case 44: return 60;
            case 27: return 43;
            case 18: return 26;
            default: return 89;
        }
    }

    private int yyr58() { // sampler_var_list : sampler_var_list sampler_var SC
        {
    /* TODO: yyrv.samp=yysv[yysp-3].samp;
    switch(yysv[yysp-2].samplerParamType) {
    case SAMPLER_PARAM_STRING:
        yyrv.samp->SetParam(yysv[yysp-2].strs[0], yysv[yysp-2].strs[1]);
        break;
    case SAMPLER_PARAM_INT:
        yyrv.samp->SetParam(yysv[yysp-2].strs[0], yysv[yysp-2].unum);
        break;
    case SAMPLER_PARAM_FLOAT:
        yyrv.samp->SetParam(yysv[yysp-2].strs[0], yysv[yysp-2].fnum);
        break;
    }*/
}
        yysv[yysp-=3] = yyrv;
        return 27;
    }

    private int yyr59() { // sampler_var_list : sampler_var SC
        {
    /* TODO: yyrv.samp=new Sampler();
    switch(yysv[yysp-2].samplerParamType) {
    case SAMPLER_PARAM_STRING:
        yyrv.samp->SetParam(yysv[yysp-2].strs[0], yysv[yysp-2].strs[1]);
        break;
    case SAMPLER_PARAM_INT:
        yyrv.samp->SetParam(yysv[yysp-2].strs[0], yysv[yysp-2].unum);
        break;
    case SAMPLER_PARAM_FLOAT:
        yyrv.samp->SetParam(yysv[yysp-2].strs[0], yysv[yysp-2].fnum);
        break;
    }*/
}
        yysv[yysp-=2] = yyrv;
        return 27;
    }

    private int yyr55() { // sampler_vars : sampler_vars COMMA sampler_var
        {
    /* TODO: yyrv.texNames=yysv[yysp-3].texNames;
    
    YYSTYPE::samplerVar sv;
    sv.binding=yysv[yysp-1].strs[0];
    sv.name=yysv[yysp-1].strs[1];
    yyrv.texNames->push_back(sv);*/
}
        yysv[yysp-=3] = yyrv;
        return 61;
    }

    private int yyr56() { // sampler_vars : sampler_var
        {
    /* TODO: yyrv.texNames=new vector<YYSTYPE::samplerVar>;
    YYSTYPE::samplerVar sv;
    sv.binding=yysv[yysp-1].strs[0];
    sv.name=yysv[yysp-1].strs[1];
    yyrv.texNames->push_back(sv);*/
}
        yysv[yysp-=1] = yyrv;
        return 61;
    }

    private int yyr25() { // shader_def : SHADER_TYPE LP INT RP EQUALS IDENTIFIER LP RP shader_layout SC
        {
    ShaderElement shader = shaders.get(((Element.Identifier)yysv[yysp-5]).getString());
    if (shader == null) {
        semanticError(((Element.Identifier)yysv[yysp-5]).getLine(), "Undefined shader " + ((Element.Identifier)yysv[yysp-5]).getString());
        shader = ERROR_SHADER;
    }

    ProgramElement.ShaderUsage usage = new ProgramElement.ShaderUsage(((ProgramElement.ShaderType)yysv[yysp-10]), ((Element.Literal)yysv[yysp-8]).getInt(), sharedCode.toString(), shader);
    yyrv = usage;

    if (shader != ERROR_SHADER) {
        //System.out.println("Use shader:\n");
        //System.out.println(usage.getSource());
    }
}
        yysv[yysp-=10] = yyrv;
        return yypshader_def();
    }

    private int yyr26() { // shader_def : SHADER_TYPE EQUALS resource_cmd SC
        {
    ShaderElement shader;
    try {
        String code = readResource(((Element.Resource)yysv[yysp-2]).getPath());
        ((Element.Resource)yysv[yysp-2]).setCode(code);
        shader = new ShaderElement(((Element.Resource)yysv[yysp-2]));
    } catch (IOException e) {
        semanticError(((Element.Resource)yysv[yysp-2]).getLine(), "Could not load shader from resource: " + ((Element.Resource)yysv[yysp-2]).getPath());
        shader = ERROR_SHADER;
    }
    
    ProgramElement.ShaderUsage usage = new ProgramElement.ShaderUsage(((ProgramElement.ShaderType)yysv[yysp-4]), -1, sharedCode.toString(), shader);
    yyrv = usage;

    if (shader != ERROR_SHADER) {
        //System.out.println("Load shader from resource " + ((Element.Resource)yysv[yysp-2]).getPath() + ":\n");
        //System.out.println(usage.getSource());
    }
}
        yysv[yysp-=4] = yyrv;
        return yypshader_def();
    }

    private int yypshader_def() {
        switch (yyst[yysp-1]) {
            case 17: return 23;
            default: return 39;
        }
    }

    private int yyr27() { // shader_layout : COLON shader_layout_list
        {
    /* TODO: yyrv.strs[0]=yysv[yysp-1].strs[0];*/
}
        yysv[yysp-=2] = yyrv;
        return 124;
    }

    private int yyr28() { // shader_layout : /* empty */
        {
    /* TODO: yyrv.strs[0]="";*/
}
        yysv[yysp-=0] = yyrv;
        return 124;
    }

    private int yyr29() { // shader_layout_list : shader_layout_list COMMA layout
        {
    /* TODO: yyrv.strs[0]=yysv[yysp-3].strs[0];
    yyrv.strs[0]+=yysv[yysp-1].strs[0];*/
}
        yysv[yysp-=3] = yyrv;
        return 128;
    }

    private int yyr30() { // shader_layout_list : layout
        {
    /* TODO: yyrv.strs[0]=yysv[yysp-1].strs[0];*/
}
        yysv[yysp-=1] = yyrv;
        return 128;
    }

    private int yyr15() { // shader_var : storage_type STORAGEQ IDENTIFIER IDENTIFIER EMPTY_ARRAY_BRACKETS location
        {
    InterfaceElement iface = interfaces.get(((Element.Identifier)yysv[yysp-4]).getString());
    if (iface != null) {
        yyrv = new ShaderElement.Variable(((Element.StorageType)yysv[yysp-6]), ((Element.StorageQualifier)yysv[yysp-5]), iface, ((Element.Identifier)yysv[yysp-3]), true, ((ShaderElement.Variable.Location)yysv[yysp-1]));
    } else {
        yyrv = new ShaderElement.Variable(((Element.StorageType)yysv[yysp-6]), ((Element.StorageQualifier)yysv[yysp-5]), ((Element.Identifier)yysv[yysp-4]).getString(), ((Element.Identifier)yysv[yysp-3]), true, ((ShaderElement.Variable.Location)yysv[yysp-1]));
    }
}
        yysv[yysp-=6] = yyrv;
        return yypshader_var();
    }

    private int yyr16() { // shader_var : storage_type STORAGEQ IDENTIFIER IDENTIFIER location
        {
    InterfaceElement iface = interfaces.get(((Element.Identifier)yysv[yysp-3]).getString());
    if (iface != null) {
        yyrv = new ShaderElement.Variable(((Element.StorageType)yysv[yysp-5]), ((Element.StorageQualifier)yysv[yysp-4]), iface, ((Element.Identifier)yysv[yysp-2]), false, ((ShaderElement.Variable.Location)yysv[yysp-1]));
    } else {
        yyrv = new ShaderElement.Variable(((Element.StorageType)yysv[yysp-5]), ((Element.StorageQualifier)yysv[yysp-4]), ((Element.Identifier)yysv[yysp-3]).getString(), ((Element.Identifier)yysv[yysp-2]), false, ((ShaderElement.Variable.Location)yysv[yysp-1]));
    }
}
        yysv[yysp-=5] = yyrv;
        return yypshader_var();
    }

    private int yypshader_var() {
        switch (yyst[yysp-1]) {
            case 19: return 29;
            default: return 67;
        }
    }

    private int yyr12() { // shader_var_list : shader_var_list COMMA shader_var
        {
    ((ShaderElement.Variables)yysv[yysp-3]).addVariable(((ShaderElement.Variable)yysv[yysp-1]));
    yyrv = ((ShaderElement.Variables)yysv[yysp-3]);
}
        yysv[yysp-=3] = yyrv;
        return 30;
    }

    private int yyr13() { // shader_var_list : shader_var
        {
    yyrv = new ShaderElement.Variables(((ShaderElement.Variable)yysv[yysp-1]));
}
        yysv[yysp-=1] = yyrv;
        return 30;
    }

    private int yyr14() { // shader_var_list : /* empty */
        {
    yyrv = new ShaderElement.Variables();
}
        yysv[yysp-=0] = yyrv;
        return 30;
    }

    private int yyr23() { // shaders_list : shaders_list shader_def
        {
    ((ProgramElement.Shaders)yysv[yysp-2]).addShader(((ProgramElement.ShaderUsage)yysv[yysp-1]));
    yyrv = ((ProgramElement.Shaders)yysv[yysp-2]);
}
        yysv[yysp-=2] = yyrv;
        return 24;
    }

    private int yyr24() { // shaders_list : shader_def
        {
    yyrv = new ProgramElement.Shaders(((ProgramElement.ShaderUsage)yysv[yysp-1]));
}
        yysv[yysp-=1] = yyrv;
        return 24;
    }

    private int yyr17() { // storage_type : STORAGET
        {
    yyrv = ((Element.StorageType)yysv[yysp-1]);
}
        yysv[yysp-=1] = yyrv;
        return 31;
    }

    private int yyr18() { // storage_type : /* empty */
        { /* None */
    yyrv = new Element.StorageType();
}
        yysv[yysp-=0] = yyrv;
        return 31;
    }

    private int yyr46() { // structure : LB value_list RB
        {
    yyrv = new ValueElement.Structure(((ValueElement.ValueList)yysv[yysp-2]));
}
        yysv[yysp-=3] = yyrv;
        return 93;
    }

    private int yyr33() { // technique_def : passes_list
        {
    yyrv = ((TechniqueElement.Passes)yysv[yysp-1]);
}
        yysv[yysp-=1] = yyrv;
        return 35;
    }

    private int yyr3() { // tok : read_shared INTERFACE IDENTIFIER read_block LB RB reset SC
        {
    ((InterfaceElement)yysv[yysp-7]).setName(((Element.Identifier)yysv[yysp-6]));
    ((InterfaceElement)yysv[yysp-7]).setSource(((Element.Block)yysv[yysp-5]));
    interfaces.put(((Element.Identifier)yysv[yysp-6]).getString(), ((InterfaceElement)yysv[yysp-7]));
    //System.out.println("Found interface: " + ((Element.Identifier)yysv[yysp-6]).getString());
}
        yysv[yysp-=8] = yyrv;
        return 3;
    }

    private int yyr4() { // tok : read_shared SHADER IDENTIFIER LP shader_var_list RP read_block LB reset RB
        {    
    ((ShaderElement)yysv[yysp-9]).setName(((Element.Identifier)yysv[yysp-8]));
    ((ShaderElement)yysv[yysp-9]).setVariables(((ShaderElement.Variables)yysv[yysp-6]));
    ((ShaderElement)yysv[yysp-9]).setBlock(((Element.Block)yysv[yysp-4]));
    shaders.put(((Element.Identifier)yysv[yysp-8]).getString(), ((ShaderElement)yysv[yysp-9]));    
    //System.out.println("Found shader: " + ((Element.Identifier)yysv[yysp-8]).getString());
}
        yysv[yysp-=10] = yyrv;
        return 3;
    }

    private int yyr5() { // tok : read_shared PROGRAM IDENTIFIER LB program_def RB reset SC
        {
    ((ProgramElement)yysv[yysp-7]).setName(((Element.Identifier)yysv[yysp-6]));
    ((ProgramElement)yysv[yysp-7]).setShaders(((ProgramElement.Shaders)yysv[yysp-4]));
    programs.put(((Element.Identifier)yysv[yysp-6]).getString(), ((ProgramElement)yysv[yysp-7]));
    //System.out.println("Found program " + ((Element.Identifier)yysv[yysp-6]).getString());
}
        yysv[yysp-=8] = yyrv;
        return 3;
    }

    private int yyr6() { // tok : read_shared INCLUDE
        {
    try {
        String code = readResource(((Element.Include)yysv[yysp-1]).getPath());
        includes.add(((Element.Include)yysv[yysp-1]).getPath());
        sharedCode.append("#line 1 ").append(includes.size()).append("\n");
        sharedCode.append(code).append("\n");
        sharedCode.append("#line ").append(((Element.Include)yysv[yysp-1]).getLine() + 1).append(" 0").append("\n");
    } catch (IOException e) {
        semanticError(((Element.Include)yysv[yysp-1]).getLine(), "Cannot open include file " + ((Element.Include)yysv[yysp-1]).getPath());
    }
    //System.out.println("Found include: " + ((Element.Include)yysv[yysp-1]).getPath());
}
        yysv[yysp-=2] = yyrv;
        return 3;
    }

    private int yyr7() { // tok : read_shared SAMPLER sampler_class LB sampler_var_list RB sampler_vars reset SC
        {
    /* TODO: Sampler* samp=yysv[yysp-5].samp;
    samp->SetParam("Type", yysv[yysp-9].strs[0]);
    string dcl=samp->Descriptor();
    if(dcl.size() == 0)
        errSem("No sampler declaration can be generated", yysv[yysp-9].lineno);
    if(yysv[yysp-7].strs[0].size()>0)
        gEffect->m_samplers[yysv[yysp-7].strs[0]]=new Sampler(*samp);
    for(vector<YYSTYPE::samplerVar>::const_iterator it=yysv[yysp-3].texNames->begin(); it!=yysv[yysp-3].texNames->end(); ++it) {
        gEffect->m_sharedCode<<"#line "<<yysv[yysp-9].lineno<<endl;
        gEffect->m_sharedCode<<it->binding<<" uniform "<<dcl<<' '<<it->name<<';'<<endl;
        gEffect->m_samplers[it->name]=new Sampler(*samp);
    }
    delete samp;
    delete yysv[yysp-3].texNames;
    gEffect->m_sharedCode<<"#line "<<glfxget_lineno()<<endl;*/

    //System.out.println("Found sampler");
}
        yysv[yysp-=9] = yyrv;
        return 3;
    }

    private int yyr8() { // tok : read_shared TECHNIQUE IDENTIFIER LB technique_def reset RB
        {
    ((TechniqueElement)yysv[yysp-6]).setName(((Element.Identifier)yysv[yysp-5]));
    ((TechniqueElement)yysv[yysp-6]).setPasses(((TechniqueElement.Passes)yysv[yysp-3]));
    techniques.add(((TechniqueElement)yysv[yysp-6]));
    //System.out.println("Found technique " + ((Element.Identifier)yysv[yysp-5]).getString());
}
        yysv[yysp-=7] = yyrv;
        return 3;
    }

    private int yyr49() { // value : IDENTIFIER
        { yyrv = new ValueElement(((Element.Identifier)yysv[yysp-1])); }
        yysv[yysp-=1] = yyrv;
        return yypvalue();
    }

    private int yyr50() { // value : BOOL
        { yyrv = new ValueElement(((Element.Literal)yysv[yysp-1])); }
        yysv[yysp-=1] = yyrv;
        return yypvalue();
    }

    private int yyr51() { // value : FLOAT
        { yyrv = new ValueElement(((Element.Literal)yysv[yysp-1])); }
        yysv[yysp-=1] = yyrv;
        return yypvalue();
    }

    private int yyr52() { // value : INT
        { yyrv = new ValueElement(((Element.Literal)yysv[yysp-1])); }
        yysv[yysp-=1] = yyrv;
        return yypvalue();
    }

    private int yypvalue() {
        switch (yyst[yysp-1]) {
            case 119: return 123;
            default: return 111;
        }
    }

    private int yyr47() { // value_list : value_list COMMA value
        {
    ((ValueElement.ValueList)yysv[yysp-3]).addValue(((ValueElement)yysv[yysp-1]));
    yyrv = ((ValueElement.ValueList)yysv[yysp-3]);
}
        yysv[yysp-=3] = yyrv;
        return yypvalue_list();
    }

    private int yyr48() { // value_list : value
        {
    yyrv = new ValueElement.ValueList(((ValueElement)yysv[yysp-1]));
}
        yysv[yysp-=1] = yyrv;
        return yypvalue_list();
    }

    private int yypvalue_list() {
        switch (yyst[yysp-1]) {
            case 99: return 112;
            default: return 118;
        }
    }

    private int yyr45() { // vector : IDENTIFIER LP value_list RP
        {
    // Check GLSL vector type
    if (ValueElement.Vector.isValidType(((Element.Identifier)yysv[yysp-4]))) {
        // Check value list type and dimension
        if (((ValueElement.ValueList)yysv[yysp-2]).isHomogeneous() && 2 <= ((ValueElement.ValueList)yysv[yysp-2]).getSize() && ((ValueElement.ValueList)yysv[yysp-2]).getSize() <= 4) {
            // Check type
            switch (((ValueElement.ValueList)yysv[yysp-2]).getHomogeneousType()) {
                case FLOAT:
                    yyrv = new ValueElement.Vector(((Element.Identifier)yysv[yysp-4]).getLine(), ((ValueElement.ValueList)yysv[yysp-2]).asFloatList());
                    break;
                case INTEGER:
                    yyrv = new ValueElement.Vector(((Element.Identifier)yysv[yysp-4]).getLine(), ((ValueElement.ValueList)yysv[yysp-2]).asIntList());
                    break;
                default:
                    yyrv = ERROR_VECTOR;
                    semanticError(((ValueElement.ValueList)yysv[yysp-2]).getLine(), "vector type");
            }
        } else {
            yyrv = ERROR_VECTOR;
            semanticError(((ValueElement.ValueList)yysv[yysp-2]).getLine(), "not homogeneous or wrong dimension vector");
        }
    } else {
        yyrv = ERROR_VECTOR;
        semanticError(((Element.Identifier)yysv[yysp-4]).getLine(), "invalid vector type " + ((Element.Identifier)yysv[yysp-4]).getString());
    }
}
        yysv[yysp-=4] = yyrv;
        return 94;
    }

    private int yyerr(int e, int n) {
        yyerrno = e;
        return n;
    }
    protected String[] yyerrmsgs = {
        "Expected identifier before interface/shader/program/technique body",
        "Pass/program/technique can not be empty",
        "Expected ';' after interface/program declaration",
        "Expected ';' after shader usage"
    };


private GLFXLexer lexer;
private int token;

private StringBuilder sharedCode = new StringBuilder();

private List<String> includes = new ArrayList<>();
private Map<String, InterfaceElement> interfaces = new HashMap<>();
private Map<String, ShaderElement> shaders = new HashMap<>();
private Map<String, ProgramElement> programs = new HashMap<>();
private Set<TechniqueElement> techniques = new HashSet<>();

private static final ShaderElement ERROR_SHADER = new ShaderElement();
private static final ProgramElement ERROR_PROGRAM = new ProgramElement();
private static final StateElement ERROR_STATE = new StateElement.Error();
private static final ValueElement.Vector ERROR_VECTOR = new ValueElement.Vector();

public GLFXParser(GLFXLexer lexer) {
    this.lexer = lexer;
    yylex();
}

public GLFXParser(InputStream is) {
    this(new GLFXLexer(is));
}

public final int yylex() {
    try {
        token = lexer.yylex();
        //System.out.println("Token: " + token);
        return token;
    } catch (IOException e) {
        throw new RuntimeException(e);
    }
}

public GLFXEffect getEffect() {
    return new GLFXEffect(sharedCode.toString(), techniques);
}

private Element.Block readBlock(char openChar, char closeChar) {
    try {
        return lexer.readBlock(openChar, closeChar);
    } catch (IOException e) {
        throw new RuntimeException(e);
    }
}

private String readResource(String path) throws IOException {
    StringBuilder text = new StringBuilder();
    try (InputStream is = GLFXParser.class.getResourceAsStream(path)) {
        if (is == null) {
            throw new IOException();
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(is));
        String line;
        while ((line = reader.readLine()) != null) {
            text.append(line).append("\n");
        }
    }
    return text.toString();
}

private void yyerror(String message) {
    message = yyerrno < 0 ? message : yyerrmsgs[yyerrno];
    StringBuilder sb = new StringBuilder();
    sb.append(lexer.getLine());
    sb.append(":error:");
    sb.append(message);
    throw new RuntimeException(sb.toString());
}

private void semanticError(int line, String message) {
    System.err.println("error:" + line + ": " + message);
}

}
