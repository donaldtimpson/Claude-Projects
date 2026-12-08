## Midterm — Linear Equations, Matrix Algebra, and Determinants (Chapters 1–3)

*Midterm · 100 points core + 5 points extra credit · time 3 hours. No calculator. Show all reasoning; partial credit is given. Justify every "yes/no" answer with a theorem, a computation, or a counterexample.*

---

### Chapter 1 — Linear Equations (27 points)

**1. Systems, Spans, and Transformations (13 points).** Let $A=\begin{bmatrix}1&2&0&3\\2&5&1&4\\-1&-1&1&-5\end{bmatrix}$ and $\mathbf b=\begin{bmatrix}1\\4\\1\end{bmatrix}$.

(a) (9 pts) Write the solution set of $A\mathbf x=\mathbf b$ in parametric vector form.

[work]: # "3.0in"

(b) (4 pts) Let $T(\mathbf x)=A\mathbf x$. Is $T$ one-to-one? Does $T$ map $\mathbb R^4$ onto $\mathbb R^3$? Justify each answer.

[work]: # "1.8in"

**2. Linear Independence (9 points).** Let $\mathbf v_1=\begin{bmatrix}1\\2\\-1\end{bmatrix}$, $\mathbf v_2=\begin{bmatrix}-1\\-1\\3\end{bmatrix}$, $\mathbf v_3=\begin{bmatrix}2\\h\\4\end{bmatrix}$.

(a) (6 pts) Find all values of $h$ for which $\{\mathbf v_1,\mathbf v_2,\mathbf v_3\}$ is linearly dependent.

[work]: # "2.5in"

(b) (3 pts) For that value of $h$, write $\mathbf v_3$ as a linear combination of $\mathbf v_1$ and $\mathbf v_2$.

[work]: # "1.5in"

**3. The Matrix of a Linear Transformation (5 points).** Let $T:\mathbb R^2\to\mathbb R^2$ first perform a horizontal shear that leaves $\mathbf e_1$ fixed and sends $\mathbf e_2$ to $\mathbf e_2+3\mathbf e_1$, and then reflect points through the $x_1$-axis.

(a) (3 pts) Find the standard matrix of $T$.

[work]: # "1.8in"

(b) (2 pts) Find $\mathbf x$ with $T(\mathbf x)=\begin{bmatrix}5\\1\end{bmatrix}$.

[work]: # "1.0in"

### Chapter 2 — Matrix Algebra (35 points)

**4. The Inverse of a Matrix (13 points).** Let $A=\begin{bmatrix}1&-1&2\\2&-1&6\\-1&2&1\end{bmatrix}$.

(a) (10 pts) Find $A^{-1}$ by row reducing $[\,A\ \ I\,]$.

[work]: # "4.0in"

(b) (3 pts) Use $A^{-1}$ to solve $A\mathbf x=\mathbf b$ for $\mathbf b=\begin{bmatrix}1\\1\\0\end{bmatrix}$.

[work]: # "1.5in"

**5. LU Factorization (8 points).** Let $A=\begin{bmatrix}2&-1&3\\6&-1&8\\-4&6&-5\end{bmatrix}$. Find an LU factorization of $A$, with $L$ unit lower triangular.

[work]: # "3.0in"

**6. Subspaces, Dimension, and Rank (14 points).** The matrix $A$ is row equivalent to the echelon form $B$:

$$A=\begin{bmatrix}1&-3&2&0&0\\-2&6&-3&1&2\\1&-3&4&3&7\\3&-9&5&0&1\end{bmatrix}\sim B=\begin{bmatrix}1&-3&2&0&0\\0&0&1&1&2\\0&0&0&1&3\\0&0&0&0&0\end{bmatrix}$$

(a) (4 pts) Find a basis for $\operatorname{Col}A$.

[work]: # "1.0in"

(b) (6 pts) Find a basis for $\operatorname{Nul}A$.

[work]: # "2.1in"

(c) (2 pts) Find $\operatorname{rank}A$ and $\dim\operatorname{Nul}A$, and show that they agree with the Rank Theorem.

[work]: # "0.6in"

(d) (2 pts) Is $\operatorname{Col}A=\mathbb R^4$? Is $\operatorname{Nul}A$ a subspace of $\mathbb R^4$ or of $\mathbb R^5$? Justify.

[work]: # "0.9in"

### Chapter 3 — Determinants (19 points)

**7. Determinants (10 points).**

(a) (6 pts) Compute $\det\begin{bmatrix}2&0&4&1\\0&0&3&0\\5&-1&6&2\\1&0&-2&3\end{bmatrix}$.

[work]: # "2.2in"

(b) (4 pts) Let $A$ and $B$ be $3\times3$ matrices with $\det A=4$ and $\det B=-1$. Find $\det(-2A)$, $\det(B^{-1}A^T)$, and $\det(A^2B^3)$.

[work]: # "1.3in"

**8. Cramer's Rule and Area (9 points).**

(a) (4 pts) Explain why Cramer's rule applies to the system below, and use it to solve the system.

$$\begin{aligned} 4x_1 - 3x_2 &= 1 \\ 2x_1 + x_2 &= 13 \end{aligned}$$

[work]: # "2.5in"

(b) (5 pts) Find the area of the parallelogram with vertices $(1,2)$, $(4,3)$, $(0,5)$, and $(3,6)$. Then find the area of its image under the linear transformation with standard matrix $\begin{bmatrix}1&2\\-1&1\end{bmatrix}$.

[work]: # "2.5in"

### Proofs and Concepts (19 points)

**9. Proofs (10 points).**

(a) (5 pts) Let $A$ be an $m\times n$ matrix, and suppose $\mathbf p$ is a solution of $A\mathbf x=\mathbf b$. Prove that if $\mathbf v_h$ is a solution of $A\mathbf x=\mathbf 0$, then $\mathbf p+\mathbf v_h$ is a solution of $A\mathbf x=\mathbf b$, and that every solution $\mathbf w$ of $A\mathbf x=\mathbf b$ has the form $\mathbf w=\mathbf p+\mathbf v_h$ for some solution $\mathbf v_h$ of $A\mathbf x=\mathbf 0$.

[work]: # "2.8in"

(b) (5 pts) Let $A$ and $B$ be $n\times n$ matrices such that $AB$ is invertible. Prove that $A$ is invertible.

[work]: # "2.5in"

**10. True or False (9 points, 3 each).** State whether each statement is true or false, and justify: cite a theorem or definition if true, give a counterexample if false.

(a) If $\{\mathbf v_1,\mathbf v_2\}$ is linearly independent and $\mathbf v_3$ is not in $\operatorname{Span}\{\mathbf v_1,\mathbf v_2\}$, then $\{\mathbf v_1,\mathbf v_2,\mathbf v_3\}$ is linearly independent.

[work]: # "1.0in"

(b) If $A$ is an $m\times n$ matrix and $\mathbf b\neq\mathbf 0$, then the set of solutions of $A\mathbf x=\mathbf b$ is a subspace of $\mathbb R^n$.

[work]: # "1.0in"

(c) If $A$ and $B$ are $n\times n$ matrices and $A$ is row equivalent to $B$, then $\det A=\det B$.

[work]: # "1.0in"

### Extra Credit (5 points ••)

Let $A$ be an $n\times n$ matrix with $A^2=A$ and $A\neq I$. Prove that $\det A=0$.

[work]: # "3.5in"

<!-- SOLUTIONS -->

## Answer Key — Midterm

**1.** (a) Row reduce $[\,A\ \ \mathbf b\,]$ ($R_2-2R_1$, $R_3+R_1$; then $R_3-R_2$; then $R_1-2R_2$):

$$\begin{bmatrix}1&2&0&3&1\\2&5&1&4&4\\-1&-1&1&-5&1\end{bmatrix}\sim\begin{bmatrix}1&2&0&3&1\\0&1&1&-2&2\\0&1&1&-2&2\end{bmatrix}\sim\begin{bmatrix}1&0&-2&7&-3\\0&1&1&-2&2\\0&0&0&0&0\end{bmatrix}.$$

So $x_1=-3+2x_3-7x_4$, $x_2=2-x_3+2x_4$, with $x_3,x_4$ free:

$$\mathbf x=\begin{bmatrix}-3\\2\\0\\0\end{bmatrix}+x_3\begin{bmatrix}2\\-1\\1\\0\end{bmatrix}+x_4\begin{bmatrix}-7\\2\\0\\1\end{bmatrix}.$$

Check: $A(-3,2,0,0)=(-3+4,\;-6+10,\;3-2)=(1,4,1)$.

(b) **Not one-to-one.** $A\mathbf x=\mathbf 0$ has free variables, so it has nontrivial solutions (Theorem 11 of §1.9). Equivalently, four vectors in $\mathbb R^3$ are dependent. **Not onto.** The echelon form has no pivot in row 3, so the columns of $A$ do not span $\mathbb R^3$ (Theorem 4 of §1.4, Theorem 12 of §1.9).

**2.** (a) Row reduce $[\,\mathbf v_1\ \mathbf v_2\ \mathbf v_3\,]$ ($R_2-2R_1$, $R_3+R_1$; then $R_3-2R_2$):

$$\begin{bmatrix}1&-1&2\\2&-1&h\\-1&3&4\end{bmatrix}\sim\begin{bmatrix}1&-1&2\\0&1&h-4\\0&2&6\end{bmatrix}\sim\begin{bmatrix}1&-1&2\\0&1&h-4\\0&0&14-2h\end{bmatrix}.$$

The set is dependent exactly when column 3 is not a pivot column, that is, when $14-2h=0$: **$h=7$**.

(b) With $h=7$, finish reducing: $\begin{bmatrix}1&-1&2\\0&1&3\\0&0&0\end{bmatrix}\sim\begin{bmatrix}1&0&5\\0&1&3\\0&0&0\end{bmatrix}$, so $c_1=5$, $c_2=3$:

$$\mathbf v_3=5\mathbf v_1+3\mathbf v_2.$$

Check: $5(1,2,-1)+3(-1,-1,3)=(2,7,4)$.

**3.** (a) Track the basis vectors. The shear sends $\mathbf e_1\mapsto\mathbf e_1$ and $\mathbf e_2\mapsto\begin{bmatrix}3\\1\end{bmatrix}$; the reflection through the $x_1$-axis then sends $\mathbf e_1\mapsto\mathbf e_1$ and $\begin{bmatrix}3\\1\end{bmatrix}\mapsto\begin{bmatrix}3\\-1\end{bmatrix}$. So

$$A=[\,T(\mathbf e_1)\ \ T(\mathbf e_2)\,]=\begin{bmatrix}1&3\\0&-1\end{bmatrix}.$$

(Equivalently, $A=\begin{bmatrix}1&0\\0&-1\end{bmatrix}\begin{bmatrix}1&3\\0&1\end{bmatrix}$: the shear acts first, so its matrix is on the right.)

(b) Solve $x_1+3x_2=5$, $-x_2=1$: $x_2=-1$, $x_1=8$. So $\mathbf x=\begin{bmatrix}8\\-1\end{bmatrix}$. Check: $A(8,-1)=(8-3,\;1)=(5,1)$.

**4.** (a) Row reduce $[\,A\ \ I\,]$ ($R_2-2R_1$, $R_3+R_1$; then $R_3-R_2$; then $R_1-2R_3$, $R_2-2R_3$; then $R_1+R_2$):

$$\left[\begin{array}{ccc|ccc}1&-1&2&1&0&0\\2&-1&6&0&1&0\\-1&2&1&0&0&1\end{array}\right]\sim\left[\begin{array}{ccc|ccc}1&-1&2&1&0&0\\0&1&2&-2&1&0\\0&0&1&3&-1&1\end{array}\right]\sim\left[\begin{array}{ccc|ccc}1&0&0&-13&5&-4\\0&1&0&-8&3&-2\\0&0&1&3&-1&1\end{array}\right]$$

$$A^{-1}=\begin{bmatrix}-13&5&-4\\-8&3&-2\\3&-1&1\end{bmatrix}.$$

(b) $\mathbf x=A^{-1}\mathbf b=\begin{bmatrix}-13&5&-4\\-8&3&-2\\3&-1&1\end{bmatrix}\begin{bmatrix}1\\1\\0\end{bmatrix}=\begin{bmatrix}-8\\-5\\2\end{bmatrix}$. Check: $A(-8,-5,2)=(-8+5+4,\;-16+5+12,\;8-10+2)=(1,1,0)$.

**5.** Reduce $A$ to echelon form with row replacements only ($R_2-3R_1$, $R_3+2R_1$; then $R_3-2R_2$):

$$\begin{bmatrix}2&-1&3\\6&-1&8\\-4&6&-5\end{bmatrix}\sim\begin{bmatrix}2&-1&3\\0&2&-1\\0&4&1\end{bmatrix}\sim\begin{bmatrix}2&-1&3\\0&2&-1\\0&0&3\end{bmatrix}=U.$$

The entries of $L$ below the diagonal are the multipliers, with signs reversed: dividing column 1 of $A$ by its pivot $2$ gives $(1,3,-2)$, and dividing $(2,4)$ by the pivot $2$ gives $(1,2)$.

$$L=\begin{bmatrix}1&0&0\\3&1&0\\-2&2&1\end{bmatrix},\qquad U=\begin{bmatrix}2&-1&3\\0&2&-1\\0&0&3\end{bmatrix}.$$

Check: row 3 of $LU$ is $-2(2,-1,3)+2(0,2,-1)+(0,0,3)=(-4,6,-5)$.

**6.** (a) The pivots of $B$ are in columns 1, 3, and 4, so the pivot columns **of $A$** form a basis for $\operatorname{Col}A$:

$$\left\{\begin{bmatrix}1\\-2\\1\\3\end{bmatrix},\ \begin{bmatrix}2\\-3\\4\\5\end{bmatrix},\ \begin{bmatrix}0\\1\\3\\0\end{bmatrix}\right\}.$$

(The columns of $B$ do **not** span $\operatorname{Col}A$: every column of $B$ has last entry $0$, but the columns of $A$ do not.)

(b) Finish reducing $B$ to reduced echelon form ($R_2-R_3$; then $R_1-2R_2$):

$$B\sim\begin{bmatrix}1&-3&0&0&2\\0&0&1&0&-1\\0&0&0&1&3\\0&0&0&0&0\end{bmatrix}.$$

So $x_1=3x_2-2x_5$, $x_3=x_5$, $x_4=-3x_5$, with $x_2,x_5$ free:

$$\mathbf x=x_2\begin{bmatrix}3\\1\\0\\0\\0\end{bmatrix}+x_5\begin{bmatrix}-2\\0\\1\\-3\\1\end{bmatrix},\qquad\text{basis for }\operatorname{Nul}A:\ \left\{\begin{bmatrix}3\\1\\0\\0\\0\end{bmatrix},\ \begin{bmatrix}-2\\0\\1\\-3\\1\end{bmatrix}\right\}.$$

(c) $\operatorname{rank}A=3$ (three pivot columns) and $\dim\operatorname{Nul}A=2$ (two free variables). Rank Theorem: $3+2=5$, the number of columns of $A$.

(d) No. $\operatorname{Col}A$ has dimension $3$, so it is a proper subspace of $\mathbb R^4$ (equivalently, $B$ has no pivot in row 4). $\operatorname{Nul}A$ is a subspace of $\mathbb R^5$, because the solutions of $A\mathbf x=\mathbf 0$ have $5$ entries, one for each column of $A$.

**7.** (a) Any correct method earns full credit. The shortest: row 2 has a single nonzero entry, $a_{23}=3$, so expand across row 2:

$$\det=3\cdot(-1)^{2+3}\det\begin{bmatrix}2&0&1\\5&-1&2\\1&0&3\end{bmatrix}=-3\det\begin{bmatrix}2&0&1\\5&-1&2\\1&0&3\end{bmatrix}.$$

In the $3\times3$, column 2 has a single nonzero entry, $-1$, in position $(2,2)$: $(-1)\cdot(-1)^{2+2}\det\begin{bmatrix}2&1\\1&3\end{bmatrix}=-(6-1)=-5$. So $\det=-3(-5)=15$.

(b) $\det(-2A)=(-2)^3\det A=-8(4)=-32$.

$\det(B^{-1}A^T)=\det(B^{-1})\det(A^T)=\dfrac{1}{\det B}\cdot\det A=\dfrac{4}{-1}=-4$ (multiplicative property, Theorem 6 of §3.2, and $\det A^T=\det A$, Theorem 5).

$\det(A^2B^3)=(\det A)^2(\det B)^3=16(-1)=-16$.

**8.** (a) $\det A=\det\begin{bmatrix}4&-3\\2&1\end{bmatrix}=4+6=10\neq0$, so $A$ is invertible and Cramer's rule applies (Theorem 7 of §3.3):

$$x_1=\frac{\det\begin{bmatrix}1&-3\\13&1\end{bmatrix}}{10}=\frac{1+39}{10}=4,\qquad x_2=\frac{\det\begin{bmatrix}4&1\\2&13\end{bmatrix}}{10}=\frac{52-2}{10}=5.$$

Check: $4(4)-3(5)=1$ and $2(4)+5=13$.

(b) From the vertex $(1,2)$, the two adjacent vertices give the edge vectors $(4,3)-(1,2)=(3,1)$ and $(0,5)-(1,2)=(-1,3)$. (Check: $(1,2)+(3,1)+(-1,3)=(3,6)$, the fourth vertex.)

$$\text{Area}=\left|\det\begin{bmatrix}3&-1\\1&3\end{bmatrix}\right|=|9+1|=10.$$

The image has area $|\det T|\cdot10=|1+2|\cdot10=30$ (Theorem 10 of §3.3).

**9.** (a) *$\mathbf p+\mathbf v_h$ is a solution.* By the linearity of the matrix–vector product,

$$A(\mathbf p+\mathbf v_h)=A\mathbf p+A\mathbf v_h=\mathbf b+\mathbf 0=\mathbf b.$$

*Every solution has this form.* Let $\mathbf w$ be any solution of $A\mathbf x=\mathbf b$, and set $\mathbf v_h=\mathbf w-\mathbf p$. Then

$$A\mathbf v_h=A\mathbf w-A\mathbf p=\mathbf b-\mathbf b=\mathbf 0,$$

so $\mathbf v_h$ is a solution of $A\mathbf x=\mathbf 0$, and $\mathbf w=\mathbf p+\mathbf v_h$. $\blacksquare$

(b) Since $AB$ is invertible, $\det(AB)\neq0$ (Theorem 4 of §3.2). By the multiplicative property (Theorem 6 of §3.2),

$$\det A\cdot\det B=\det(AB)\neq0,$$

so $\det A\neq0$, and $A$ is invertible (Theorem 4 of §3.2). $\blacksquare$

(Another proof: let $C=(AB)^{-1}$. Then $A(BC)=(AB)C=I$, so $A$ has a right inverse, and by the Invertible Matrix Theorem a square matrix with $AD=I$ for some $D$ is invertible.)

**10.** (a) **True.** Suppose the set were dependent. By Theorem 7 of §1.7, some vector in it is a linear combination of the vectors before it. It is not $\mathbf v_1$: $\mathbf v_1\neq\mathbf 0$, since an independent set cannot contain $\mathbf 0$. It is not $\mathbf v_2$: then $\{\mathbf v_1,\mathbf v_2\}$ would be dependent. It is not $\mathbf v_3$: $\mathbf v_3$ is not in $\operatorname{Span}\{\mathbf v_1,\mathbf v_2\}$. This contradiction shows the set is independent.

(Both hypotheses are needed: with $\mathbf v_1=(1,0,0)$, $\mathbf v_2=(2,0,0)$, $\mathbf v_3=(0,1,0)$, $\mathbf v_3$ is not a combination of $\mathbf v_1,\mathbf v_2$, yet $2\mathbf v_1-\mathbf v_2=\mathbf 0$.)

(b) **False.** A subspace must contain $\mathbf 0$, but $A\mathbf 0=\mathbf 0\neq\mathbf b$, so $\mathbf 0$ is not a solution. (The solution set may even be empty.)

(c) **False.** Row equivalence allows scaling and interchanging rows, and those change the determinant (Theorem 3 of §3.2). Example: $A=I_2$ is row equivalent to $B=2I_2$ (scale each row by $2$), but $\det A=1$ and $\det B=4$.

### Extra Credit

Suppose, for contradiction, that $\det A\neq0$. Then $A$ is invertible (Theorem 4 of §3.2). Multiply both sides of $A^2=A$ on the left by $A^{-1}$:

$$A^{-1}A^2=A^{-1}A\quad\Longrightarrow\quad A=I,$$

which contradicts $A\neq I$. So $\det A=0$. $\blacksquare$

(Taking determinants alone is not enough: $(\det A)^2=\det A$ gives only $\det A=0$ or $\det A=1$, and the hypothesis $A\neq I$ is what rules out $1$.)
